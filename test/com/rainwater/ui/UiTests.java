package com.rainwater.ui;

import com.rainwater.DemoDataSeeder;
import com.rainwater.model.Installation;
import com.rainwater.service.ReportService;
import com.rainwater.util.DatabaseInitializer;

import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Checks the Swing screens on a real window: layout at the smallest and the default window size,
 * the figures shown, and complete user actions (typing, clicking, answering the dialogs).
 * Like the other tests, run it from an EMPTY temporary folder (it writes data/rainwater.db there).
 * It needs a desktop (it opens the window for a few seconds). See docs/testing.md.
 *
 *   demo    loads the demo data, then checks every screen and the main user actions
 *   empty   checks every screen on a database without any data
 */
public class UiTests {

    static int passed = 0, failed = 0;
    static MainFrame frame;

    static final String[] SCREENS = {"Dashboard", "Buildings", "Installations", "Rainfall", "Storage",
            "Water Usage", "Reports"};

    static void check(String name, boolean ok) {
        if (ok) { passed++; System.out.println("PASS  " + name); }
        else { failed++; System.out.println("FAIL  " + name); }
    }

    public static void main(String[] args) throws Exception {
        try {
            run(args);
        } catch (Exception e) {
            e.printStackTrace(System.out);
            System.out.println("FAIL  unexpected error: " + e);
            System.exit(1);
        }
    }

    static void run(String[] args) throws Exception {
        if (GraphicsEnvironment.isHeadless()) {
            System.out.println("UiTests needs a desktop (not headless); nothing was checked.");
            System.exit(1);
        }
        // a hanging dialog must not block the test run forever
        Thread watchdog = new Thread(() -> {
            try { Thread.sleep(180_000); } catch (InterruptedException e) { return; }
            System.out.println("FAIL  timed out (a dialog may have been left open)");
            System.exit(1);
        });
        watchdog.setDaemon(true);
        watchdog.start();

        boolean demo = args.length == 0 || args[0].equals("demo");
        DatabaseInitializer.initialize();
        if (demo) {
            DemoDataSeeder.seedOnFirstRun(line -> { });
        }
        onEdt(() -> {
            Theme.install();
            frame = new MainFrame();
            frame.setVisible(true);
            return null;
        });

        for (Dimension size : new Dimension[]{new Dimension(1020, 660), new Dimension(1240, 780)}) {
            onEdt(() -> { frame.setSize(size); frame.validate(); return null; });
            for (String screen : SCREENS) {
                layoutChecks(screen, size.width + "x" + size.height);
            }
        }
        onEdt(() -> { frame.setSize(1240, 780); frame.validate(); return null; });

        if (demo) {
            demoFigures();
            reports();
            buildingActions();
            rainfallAndUsageActions();
        } else {
            emptyFigures();
        }

        onEdt(() -> { frame.dispose(); return null; });
        System.out.println(passed + " passed, " + failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }

    // ---------------------------------------------------------------- layout

    /** Opens a screen and checks that nothing is cut off and that it can be painted. */
    static void layoutChecks(String screen, String size) throws Exception {
        List<String> problems = onEdt(() -> {
            frame.showScreen(screen);
            frame.validate();
            RefreshablePanel panel = current();
            JScrollPane page = (JScrollPane) panel.getComponent(0);
            Container view = (Container) page.getViewport().getView();
            List<String> found = new ArrayList<>();
            collectProblems(view, view, found);
            for (JScrollPane inner : all(view, JScrollPane.class)) {
                if (inner.getViewport().getHeight() < 150) {
                    found.add("table area only " + inner.getViewport().getHeight() + " px high");
                }
            }
            if (page.getViewport().getViewPosition().y != 0) {
                found.add("screen did not open at the top");
            }
            BufferedImage image = new BufferedImage(panel.getWidth(), panel.getHeight(), BufferedImage.TYPE_INT_RGB);
            panel.paint(image.getGraphics());
            return found;
        });
        check(screen + " at " + size + ": all controls and texts fully visible"
                + (problems.isEmpty() ? "" : " " + problems), problems.isEmpty());
    }

    /** Buttons, fields, combo boxes and labels must lie inside every parent and not be shortened. */
    static void collectProblems(Container root, Container c, List<String> found) {
        for (Component child : c.getComponents()) {
            if (!child.isVisible() || child.getWidth() == 0) {
                continue;
            }
            if (child instanceof JScrollPane || child instanceof JTable) {
                continue; // tables scroll on their own
            }
            boolean control = child instanceof AbstractButton || child instanceof JTextField
                    || child instanceof JComboBox || child instanceof JLabel;
            if (control) {
                String name = describe(child);
                for (Container p = child.getParent(); p != null && p != root.getParent(); p = p.getParent()) {
                    Rectangle r = SwingUtilities.convertRectangle(child.getParent(), child.getBounds(), p);
                    if (r.x < 0 || r.x + r.width > p.getWidth() + 1) {
                        found.add(name + " sticks out of its container");
                        break;
                    }
                }
                if (child instanceof JLabel label && label.getText() != null && !label.getText().isBlank()
                        && label.getWidth() + 1 < label.getPreferredSize().width) {
                    found.add(name + " is shortened");
                }
            }
            if (child instanceof Container inner && !(child instanceof JComboBox)) {
                collectProblems(root, inner, found);
            }
        }
    }

    static String describe(Component c) {
        String text = c instanceof JLabel l ? l.getText() : c instanceof AbstractButton b ? b.getText() : "";
        if (text != null && text.length() > 40) {
            text = text.substring(0, 40) + "...";
        }
        return c.getClass().getSimpleName() + " '" + text + "'";
    }

    // ---------------------------------------------------------------- figures

    static void demoFigures() throws Exception {
        onEdt(() -> { frame.showScreen("Dashboard"); return null; });
        DashboardPanel dash = (DashboardPanel) screen("Dashboard");
        check("dashboard: 3 buildings", "3".equals(text(dash, "buildings")));
        check("dashboard: 3 active installations", "3".equals(text(dash, "installations")));
        check("dashboard: collected 95,981 L", "95,981 L".equals(text(dash, "collected")));
        check("dashboard: stored 53,866 L", "53,866 L".equals(text(dash, "stored")));
        check("dashboard: consumed 29,700 L", "29,700 L".equals(text(dash, "consumed")));
        check("dashboard: overflow 12,415 L", "12,415 L".equals(text(dash, "overflow")));
        int gauges = onEdt(() -> all(dash, Gauge.class).size());
        check("dashboard: one water gauge per tank (4)", gauges == 4);

        TrendChart chart = onEdt(() -> all(dash, TrendChart.class).get(0));
        String tip = onEdt(() -> {
            Rectangle plot = new Rectangle(58, 44, chart.getWidth() - 108, chart.getHeight() - 88);
            int x = plot.x + plot.width / 12; // middle of the first of six months
            return chart.getToolTipText(new MouseEvent(chart, MouseEvent.MOUSE_MOVED, 0, 0, x, plot.y + 10, 0, false));
        });
        check("chart: hovering the first month shows June 2026 figures",
                tip != null && tip.contains("June 2026") && tip.contains("Rainfall"));

        check("buildings table: 3 rows", rows("Buildings") == 3);
        check("installations table: 4 rows", rows("Installations") == 4);
        check("rainfall table: 10 rows", rows("Rainfall") == 10);
        check("water usage table: 7 rows", rows("Water Usage") == 7);
        check("storage history of tank #1: 5 rows", rows("Storage") == 5);

        int idWidth = onEdt(() -> table(screen("Buildings")).getColumnModel().getColumn(0).getWidth());
        check("ID column stays narrow (" + idWidth + " px)", idWidth <= 60);

        String storage = onEdt(() -> {
            frame.showScreen("Storage");
            return ((JLabel) field(screen("Storage"), "percentLabel")).getText();
        });
        check("storage: tank #1 shows '100.0% full' and the overflow warning",
                storage.startsWith("100.0% full") && storage.contains("nearly full"));
    }

    static void emptyFigures() throws Exception {
        onEdt(() -> { frame.showScreen("Dashboard"); return null; });
        DashboardPanel dash = (DashboardPanel) screen("Dashboard");
        check("empty dashboard: 0 buildings", "0".equals(text(dash, "buildings")));
        check("empty dashboard: 0 L stored", "0 L".equals(text(dash, "stored")));
        boolean hint = onEdt(() -> all(dash, JLabel.class).stream()
                .anyMatch(l -> l.getText() != null && l.getText().startsWith("No installations yet")));
        check("empty dashboard: explains that there are no installations", hint);
        for (String s : new String[]{"Buildings", "Installations", "Rainfall", "Water Usage", "Storage"}) {
            check("empty " + s + " table: 0 rows", rows(s) == 0);
        }
        String preview = onEdt(() -> {
            frame.showScreen("Rainfall");
            return ((JLabel) field(screen("Rainfall"), "infoLabel")).getText();
        });
        check("empty rainfall screen: asks for an active installation", preview.startsWith("No active installation"));
    }

    static void reports() throws Exception {
        ReportsPanel reports = (ReportsPanel) screen("Reports");
        onEdt(() -> { frame.showScreen("Reports"); return null; });
        @SuppressWarnings("unchecked")
        JComboBox<ReportService.Type> type = onEdt(() -> (JComboBox<ReportService.Type>) field(reports, "typeCombo"));
        for (ReportService.Type t : ReportService.Type.values()) {
            String result = onEdt(() -> {
                type.setSelectedItem(t);
                JTable table = table(reports);
                boolean datesOn = ((JTextField) field(reports, "fromField")).isEnabled();
                return table.getRowCount() + " " + table.getColumnCount() + " " + datesOn;
            });
            String[] p = result.split(" ");
            check("report '" + t + "': rows shown and date fields " + (t.usesDates() ? "enabled" : "disabled"),
                    Integer.parseInt(p[0]) > 0 && Integer.parseInt(p[1]) > 1
                            && Boolean.parseBoolean(p[2]) == t.usesDates());
            layoutChecks("Reports", "'" + t + "'");
        }
        int filtered = onEdt(() -> {
            type.setSelectedItem(ReportService.Type.MONTHLY_COLLECTION);
            ((JTextField) field(reports, "fromField")).setText("2026-08-01");
            ((JTextField) field(reports, "toField")).setText("2026-08-31");
            button(reports, "Show report").doClick();
            return table(reports).getRowCount();
        });
        check("monthly report filtered to August: 1 row", filtered == 1);
        int cleared = onEdt(() -> {
            button(reports, "Clear dates").doClick();
            return table(reports).getRowCount();
        });
        check("'Clear dates' shows all 6 months again", cleared == 6);
    }

    // ---------------------------------------------------------------- user actions

    static void buildingActions() throws Exception {
        BuildingPanel panel = (BuildingPanel) screen("Buildings");
        onEdt(() -> { frame.showScreen("Buildings"); return null; });

        onEdt(() -> { setText(panel, "nameField", ""); setText(panel, "roofField", "120"); return null; });
        String msg = clickAndAnswer(button(panel, "Add building"), "OK");
        check("add building without a name -> warning dialog (" + msg + ")", msg.toLowerCase().contains("name"));

        onEdt(() -> {
            setText(panel, "nameField", "Sports Hall");
            setText(panel, "addressField", "East Gate");
            setText(panel, "roofField", "300");
            return null;
        });
        msg = clickAndAnswer(button(panel, "Add building"), "OK");
        check("add building -> 'Building added.'", msg.contains("Building added."));
        check("buildings table now has 4 rows", rows("Buildings") == 4);

        onEdt(() -> { table(panel).setRowSelectionInterval(3, 3); return null; });
        String name = onEdt(() -> ((JTextField) field(panel, "nameField")).getText());
        check("selecting a row fills the form", "Sports Hall".equals(name));

        msg = clickAndAnswer(button(panel, "Delete selected"), "No");
        check("delete asks for confirmation (" + msg + ")", msg.contains("Delete building 'Sports Hall'?"));
        check("answering No keeps the building and the selection",
                onEdt(() -> table(panel).getRowCount() == 4 && table(panel).getSelectedRow() == 3));
        clickAndAnswer(button(panel, "Delete selected"), "Yes");
        String done = lastDialog.get();
        check("answering Yes deletes it", rows("Buildings") == 3 && done.contains("Building deleted."));
    }

    static void rainfallAndUsageActions() throws Exception {
        RainfallPanel rain = (RainfallPanel) screen("Rainfall");
        onEdt(() -> { frame.showScreen("Rainfall"); return null; });
        String preview = onEdt(() -> {
            selectTank(rain, "Library Building");
            setText(rain, "rainfallField", "50");
            return ((JLabel) field(rain, "previewLabel")).getText();
        });
        // 50 mm x 420 m2 x 0.80 = 16,800 L
        check("rainfall preview while typing: 16,800.00 L (" + preview + ")", preview.contains("16,800.00 L"));

        onEdt(() -> { setText(rain, "dateField", "2026-12-01"); return null; });
        String msg = clickAndAnswer(button(rain, "Record rainfall"), "OK");
        check("record rainfall -> summary with overflow", msg.contains("Rainfall recorded.") && msg.contains("Overflow"));
        check("rainfall table now has 11 rows", rows("Rainfall") == 11);

        WaterUsagePanel use = (WaterUsagePanel) screen("Water Usage");
        onEdt(() -> { frame.showScreen("Water Usage"); return null; });
        String available = onEdt(() -> {
            selectTank(use, "Library Building");
            return ((JLabel) field(use, "availableLabel")).getText();
        });
        check("water available after the rain: 10,000.00 L (" + available + ")", "10,000.00 L".equals(available));
        onEdt(() -> {
            setText(use, "dateField", "2026-12-02");
            setText(use, "quantityField", "999999");
            return null;
        });
        msg = clickAndAnswer(button(use, "Record withdrawal"), "OK");
        check("withdrawing more than stored -> warning", !msg.contains("Withdrawal recorded."));
        onEdt(() -> { setText(use, "quantityField", "1500"); return null; });
        msg = clickAndAnswer(button(use, "Record withdrawal"), "OK");
        check("withdraw 1,500 L -> 'Withdrawal recorded.'", msg.contains("Withdrawal recorded."));
        String after = onEdt(() -> ((JLabel) field(use, "availableLabel")).getText());
        check("water available updated to 8,500.00 L", "8,500.00 L".equals(after));

        onEdt(() -> { frame.showScreen("Dashboard"); return null; });
        check("dashboard reflects the new records (consumed 31,200 L)",
                "31,200 L".equals(text(screen("Dashboard"), "consumed")));
    }

    static void selectTank(Object panel, String building) {
        @SuppressWarnings("unchecked")
        JComboBox<Installation> combo = (JComboBox<Installation>) field(panel, "installationCombo");
        for (int i = 0; i < combo.getItemCount(); i++) {
            if (combo.getItemAt(i).buildingName().equals(building)) {
                combo.setSelectedIndex(i);
                return;
            }
        }
        throw new IllegalStateException("no installation for " + building);
    }

    static final AtomicReference<String> lastDialog = new AtomicReference<>("");

    /**
     * Clicks a button that opens one or more message dialogs. Answers the first with the given
     * button and any following ones with OK. Returns the text of the first dialog.
     */
    static String clickAndAnswer(JButton button, String answer) throws Exception {
        SwingUtilities.invokeLater(button::doClick);
        String first = null;
        String reply = answer;
        while (true) {
            JDialog dialog = waitForDialog(first == null ? 10_000 : 1_500);
            if (dialog == null) {
                break;
            }
            String text = onEdt(() -> String.join("\n", all(dialog, JLabel.class).stream()
                    .map(JLabel::getText).filter(t -> t != null).toList()));
            lastDialog.set(text);
            if (first == null) {
                first = text;
            }
            String press = reply;
            onEdt(() -> { button(dialog, press).doClick(); return null; });
            while (onEdt(dialog::isShowing)) {
                Thread.sleep(20);
            }
            reply = "OK";
        }
        onEdt(() -> null); // let the screen finish refreshing
        return first == null ? "(no dialog)" : first;
    }

    static JDialog waitForDialog(long millis) throws Exception {
        long end = System.currentTimeMillis() + millis;
        while (System.currentTimeMillis() < end) {
            JDialog found = onEdt(() -> {
                for (Window w : Window.getWindows()) {
                    if (w instanceof JDialog d && d.isShowing()) {
                        return d;
                    }
                }
                return null;
            });
            if (found != null) {
                return found;
            }
            Thread.sleep(30);
        }
        return null;
    }

    // ---------------------------------------------------------------- helpers

    static RefreshablePanel current() {
        for (RefreshablePanel p : all(frame.getContentPane(), RefreshablePanel.class)) {
            if (p.isShowing()) {
                return p;
            }
        }
        throw new IllegalStateException("no screen shown");
    }

    static RefreshablePanel screen(String name) throws Exception {
        return onEdt(() -> {
            Field f = MainFrame.class.getDeclaredField("screens");
            f.setAccessible(true);
            return ((java.util.Map<?, ?>) f.get(frame)).get(name) instanceof RefreshablePanel p ? p : null;
        });
    }

    static int rows(String name) throws Exception {
        return onEdt(() -> {
            frame.showScreen(name);
            return table(screen(name)).getRowCount();
        });
    }

    static JTable table(Container c) {
        return all(c, JTable.class).get(0);
    }

    static String text(Object panel, String fieldName) throws Exception {
        return onEdt(() -> ((JLabel) field(panel, fieldName)).getText());
    }

    static void setText(Object panel, String fieldName, String value) {
        ((JTextField) field(panel, fieldName)).setText(value);
    }

    static Object field(Object owner, String name) {
        try {
            Field f = owner.getClass().getDeclaredField(name);
            f.setAccessible(true);
            return f.get(owner);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static JButton button(Container c, String text) {
        for (JButton b : all(c, JButton.class)) {
            if (text.equals(b.getText())) {
                return b;
            }
        }
        throw new IllegalStateException("no button '" + text + "'");
    }

    static <T> List<T> all(Container c, Class<T> type) {
        List<T> list = new ArrayList<>();
        for (Component child : c.getComponents()) {
            if (type.isInstance(child)) {
                list.add(type.cast(child));
            }
            if (child instanceof Container inner) {
                list.addAll(all(inner, type));
            }
        }
        return list;
    }

    static <T> T onEdt(Callable<T> task) throws Exception {
        if (SwingUtilities.isEventDispatchThread()) {
            return task.call();
        }
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Exception> error = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                result.set(task.call());
            } catch (Exception e) {
                error.set(e);
            }
        });
        if (error.get() != null) {
            throw error.get();
        }
        return result.get();
    }
}
