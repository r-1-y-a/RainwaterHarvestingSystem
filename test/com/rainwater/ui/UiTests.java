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

    static final String[] SCREENS = {"Dashboard", "Smart Water Planning", "Buildings", "Installations", "Rainfall",
            "Storage", "Water Usage", "Reports", "Institution"};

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
            planningScreen();
            reports();
            buildingActions();
            institutionActions();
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
        check("dashboard: 17 buildings", "17".equals(text(dash, "buildings")));
        check("dashboard: 17 active installations", "17".equals(text(dash, "installations")));
        check("dashboard: collected 5,129,090 L", "5,129,090 L".equals(text(dash, "collected")));
        check("dashboard: stored 195,440 L", "195,440 L".equals(text(dash, "stored")));
        check("dashboard: consumed 2,305,400 L", "2,305,400 L".equals(text(dash, "consumed")));
        check("dashboard: overflow 2,628,250 L", "2,628,250 L".equals(text(dash, "overflow")));
        int gauges = onEdt(() -> all(dash, Gauge.class).size());
        check("dashboard: one water gauge per tank (18)", gauges == 18);
        check("dashboard planning: 7 below, 5 meeting, 5 with surplus", "7".equals(text(dash, "belowCount"))
                && "5".equals(text(dash, "metCount")) && "5".equals(text(dash, "surplusCount")));
        check("dashboard planning: demand 32,100 L, reserve 196,800 L, available 195,440 L",
                "32,100 L".equals(text(dash, "demandTotal")) && "196,800 L".equals(text(dash, "reserveTotal"))
                && "195,440 L".equals(text(dash, "availableTotal")));
        check("dashboard planning: surplus 50,500 L, deficit 48,660 L", "50,500 L".equals(text(dash, "surplusTotal"))
                && "48,660 L".equals(text(dash, "deficitTotal")));
        String subtitle = onEdt(() -> ((JLabel) field(field(dash, "header"), "subtitleLabel")).getText());
        check("dashboard shows the institution name (" + subtitle + ")", subtitle.startsWith("RNS Institute of Technology"));
        String reserveTip = onEdt(() -> {
            ReserveChart rc = (ReserveChart) field(dash, "reserveChart");
            int y = rc.getPreferredSize().height - 8 - 17 * 40 + 20; // middle of the first row
            return rc.getToolTipText(new MouseEvent(rc, MouseEvent.MOUSE_MOVED, 0, 0, 300, y, 0, false));
        });
        check("reserve chart: hovering the first row shows Boys' Hostel Block 1 figures",
                reserveTip != null && reserveTip.contains("Boys' Hostel Block 1") && reserveTip.contains("Surplus"));

        TrendChart chart = onEdt(() -> all(dash, TrendChart.class).get(0));
        String tip = onEdt(() -> {
            Rectangle plot = new Rectangle(58, 44, chart.getWidth() - 108, chart.getHeight() - 88);
            int x = plot.x + plot.width / 12; // middle of the first of six months
            return chart.getToolTipText(new MouseEvent(chart, MouseEvent.MOUSE_MOVED, 0, 0, x, plot.y + 10, 0, false));
        });
        check("chart: hovering the first month shows June 2026 figures",
                tip != null && tip.contains("June 2026") && tip.contains("Rainfall"));

        check("buildings table: 17 rows", rows("Buildings") == 17);
        check("installations table: 18 rows", rows("Installations") == 18);
        check("rainfall table: 340 rows", rows("Rainfall") == 340);
        check("water usage table: 248 rows", rows("Water Usage") == 248);
        check("storage history of tank #1 (Computer Science & IT Block): 34 rows", rows("Storage") == 34);

        int idWidth = onEdt(() -> table(screen("Buildings")).getColumnModel().getColumn(0).getWidth());
        check("ID column stays narrow (" + idWidth + " px)", idWidth <= 60);

        String storage = onEdt(() -> {
            frame.showScreen("Storage");
            return ((JLabel) field(screen("Storage"), "percentLabel")).getText();
        });
        check("storage: tank #1 shows '33.6% full' without the overflow warning (" + storage + ")",
                storage.startsWith("33.6% full") && !storage.contains("nearly full"));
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
        PlanningPanel planning = (PlanningPanel) screen("Smart Water Planning");
        onEdt(() -> { frame.showScreen("Smart Water Planning"); return null; });
        check("empty planning screen: counts 0 · 0 · 0", "0 · 0 · 0".equals(text(planning, "counts")));
        boolean noBuildings = onEdt(() -> all(planning, javax.swing.JTextArea.class).stream()
                .anyMatch(t -> t.getText().startsWith("No buildings yet")));
        check("empty planning screen: explains that there are no buildings", noBuildings);
        InstitutionPanel inst = (InstitutionPanel) screen("Institution");
        String note = onEdt(() -> {
            frame.showScreen("Institution");
            return ((JLabel) field(inst, "placeholderNote")).getText();
        });
        check("empty database: institution screen asks for the real details", note.contains("placeholder"));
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
        check("'Clear dates' shows all 7 months again", cleared == 7);

        // the reserve report: building filter and CSV export
        @SuppressWarnings("unchecked")
        JComboBox<Object> building = onEdt(() -> (JComboBox<Object>) field(reports, "buildingCombo"));
        boolean disabledBefore = onEdt(() -> !building.isEnabled());
        int allRows = onEdt(() -> {
            type.setSelectedItem(ReportService.Type.RESERVE_OPTIMISATION);
            return table(reports).getRowCount();
        });
        check("reserve report: building filter only for this report; 17 buildings listed",
                disabledBefore && onEdt(building::isEnabled) && allRows == 17);
        int columns = onEdt(() -> table(reports).getColumnCount());
        check("reserve report: 14 columns", columns == 14);
        String summary = onEdt(() -> ((javax.swing.JTextArea) field(reports, "summaryText")).getText());
        check("reserve report summary: institutional totals", summary.contains("Required reserve: 196,800.00 L")
                && summary.contains("Surplus: 50,500.00 L") && summary.contains("Deficit: 48,660.00 L")
                && summary.contains("Below reserve: 7, reserve met: 5, surplus: 5"));
        String filtered1 = onEdt(() -> {
            for (int i = 0; i < building.getItemCount(); i++) {
                if (building.getItemAt(i).toString().equals("Central Library")) {
                    building.setSelectedIndex(i);
                }
            }
            JTable t = table(reports);
            return t.getRowCount() + " " + t.getValueAt(0, 0) + " | " + t.getValueAt(0, 12);
        });
        check("reserve report filtered to Central Library (" + filtered1 + ")",
                filtered1.equals("1 Central Library | Reserve achieved"));
        layoutChecks("Reports", "'reserve report'");
        java.io.File csv = new java.io.File("central-library-reserve.csv");
        String saved = clickAndAnswer(() -> reports.exportTo(csv), "OK");
        String content = java.nio.file.Files.readString(csv.toPath());
        check("CSV export: confirmation and file content", saved.contains("Report saved as")
                && content.contains("Building,Use,\"Daily requirement (manual, L)\"")
                && content.contains("Central Library,Library,400,"));
        onEdt(() -> { building.setSelectedIndex(0); type.setSelectedIndex(0); return null; });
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
            setText(panel, "demandField", "-20");
            return null;
        });
        msg = clickAndAnswer(button(panel, "Add building"), "OK");
        check("negative daily requirement -> warning (" + msg + ")", msg.contains("cannot be negative"));
        onEdt(() -> {
            setText(panel, "demandField", "900");
            setText(panel, "reserveField", "3");
            ((JComboBox<?>) field(panel, "useCombo")).getEditor().setItem("Sports");
            ((javax.swing.JCheckBox) field(panel, "sharingBox")).setSelected(true);
            return null;
        });
        msg = clickAndAnswer(button(panel, "Add building"), "OK");
        check("add building with demand -> 'Building added.'", msg.contains("Building added."));
        check("buildings table now has 18 rows", rows("Buildings") == 18);
        String sports = onEdt(() -> {
            JTable t = table(panel);
            for (int r = 0; r < t.getRowCount(); r++) {
                if ("Sports Hall".equals(t.getValueAt(r, 1))) {
                    return t.getValueAt(r, 2) + " | " + t.getValueAt(r, 4) + " | " + t.getValueAt(r, 5) + " | "
                            + t.getValueAt(r, 6) + " | " + t.getValueAt(r, 7) + " | " + t.getValueAt(r, 8);
                }
            }
            return "";
        });
        check("table shows use, requirement, reserve, required reserve, status, sharing (" + sports + ")",
                sports.equals("Sports | 900.00 | 3 | 2,700.00 | No active storage | Yes"));

        int sportsRow = onEdt(() -> rowOf(table(panel), "Sports Hall"));
        onEdt(() -> { table(panel).setRowSelectionInterval(sportsRow, sportsRow); return null; });
        String name = onEdt(() -> ((JTextField) field(panel, "nameField")).getText());
        check("selecting a row fills the form", "Sports Hall".equals(name));

        msg = clickAndAnswer(button(panel, "Delete selected"), "No");
        check("delete asks for confirmation (" + msg + ")", msg.contains("Delete building 'Sports Hall'?"));
        check("answering No keeps the building and the selection",
                onEdt(() -> table(panel).getRowCount() == 18 && table(panel).getSelectedRow() == sportsRow));
        clickAndAnswer(button(panel, "Delete selected"), "Yes");
        String done = lastDialog.get();
        check("answering Yes deletes it", rows("Buildings") == 17 && done.contains("Building deleted."));
    }

    /** The planning screen with the demo data. */
    static void planningScreen() throws Exception {
        PlanningPanel panel = (PlanningPanel) screen("Smart Water Planning");
        onEdt(() -> { frame.showScreen("Smart Water Planning"); return null; });
        check("planning: daily demand 32,100 L/day", "32,100 L/day".equals(text(panel, "demand")));
        check("planning: reserve required 196,800 L", "196,800 L".equals(text(panel, "required")));
        check("planning: water available 195,440 L", "195,440 L".equals(text(panel, "available")));
        check("planning: surplus 50,500 L and deficit 48,660 L", "50,500 L".equals(text(panel, "surplus"))
                && "48,660 L".equals(text(panel, "deficit")));
        check("planning: 7 below · 5 met · 5 surplus", "7 · 5 · 5".equals(text(panel, "counts")));
        List<String> labels = onEdt(() -> all(panel, JLabel.class).stream().map(JLabel::getText).toList());
        check("planning: each status shown", labels.contains("BELOW RESERVE") && labels.contains("RESERVE ACHIEVED")
                && labels.contains("SURPLUS AVAILABLE") && labels.contains("LOW STORAGE")
                && labels.contains("LOW STORAGE  ·  CAPACITY SHORT") && labels.contains("BELOW RESERVE  ·  CAPACITY SHORT"));
        check("planning: one entry per building (17), with the campus names",
                labels.contains("Computer Science & IT Block") && labels.contains("Dr. R.N. Shetty Auditorium")
                && labels.contains("Boys' Hostel Block 3") && labels.stream().filter(l -> l.equals("BELOW RESERVE")).count() == 4);
        check("planning: opportunity marked as needing approval",
                labels.contains("POTENTIAL OPPORTUNITY  ·  NEEDS HUMAN APPROVAL"));
        List<String> texts = onEdt(() -> all(panel, javax.swing.JTextArea.class).stream()
                .map(javax.swing.JTextArea::getText).toList());
        check("planning: recommendations shown (below, surplus, low, achieved, capacity, review)",
                texts.stream().anyMatch(t -> t.startsWith("Below the 7-day reserve by 5,600.00 L"))
                && texts.stream().anyMatch(t -> t.startsWith("19,000.00 L above the reserve target"))
                && texts.stream().anyMatch(t -> t.startsWith("Critically low: water for only 0.5 days"))
                && texts.stream().anyMatch(t -> t.startsWith("Reserve achieved (10.5 days of water)"))
                && texts.stream().anyMatch(t -> t.contains("exceeds the active tank capacity"))
                && texts.stream().anyMatch(t -> t.contains("Review the configured requirement")));
        long opportunities = onEdt(() -> all(panel, JLabel.class).stream()
                .filter(l -> "POTENTIAL OPPORTUNITY  ·  NEEDS HUMAN APPROVAL".equals(l.getText())).count());
        check("planning: 5 opportunities listed", opportunities == 5);
        check("planning: Auditorium -> Boys' Hostel Block 2 opportunity", texts.stream().anyMatch(t ->
                t.startsWith("Dr. R.N. Shetty Auditorium has 19,000.00 L above its reserve target, while Boys' Hostel Block 2")));
        check("planning: notes for buildings without an arrangement", texts.stream().anyMatch(t ->
                t.contains("no sharing arrangement is recorded for Boys' Hostel Block 3")));
        boolean wrapped = onEdt(() -> all(panel, javax.swing.JTextArea.class).stream()
                .allMatch(t -> t.getWidth() > 0 && t.getHeight() >= t.getPreferredSize().height - 1));
        check("planning: every text block has room for all its lines", wrapped);

        // the historical suggestion on the Buildings screen
        BuildingPanel buildings = (BuildingPanel) screen("Buildings");
        String suggestion = onEdt(() -> {
            frame.showScreen("Buildings");
            int r = rowOf(table(buildings), "Civil Engineering Block");
            table(buildings).setRowSelectionInterval(r, r);
            return ((JLabel) field(buildings, "suggestionLabel")).getText();
        });
        check("buildings: estimate from records offered (" + suggestion + ")",
                suggestion.startsWith("Estimated from records: 1,730 L/day"));
        String filled = onEdt(() -> {
            button(buildings, "Use suggestion").doClick();
            return ((JTextField) field(buildings, "demandField")).getText();
        });
        check("'Use suggestion' only fills the field", "1730".equals(filled));
        String stored = onEdt(() -> {
            frame.showScreen("Buildings"); // reload from the database without saving
            return table(buildings).getValueAt(rowOf(table(buildings), "Civil Engineering Block"), 4).toString();
        });
        check("...and nothing is saved until the user saves (" + stored + ")", "1,800.00".equals(stored));
        String lab = onEdt(() -> {
            int r = rowOf(table(buildings), "MCA Department Building");
            table(buildings).setRowSelectionInterval(r, r);
            return ((JLabel) field(buildings, "suggestionLabel")).getText()
                    + " visible=" + button(buildings, "Use suggestion").isVisible();
        });
        check("buildings: not enough data for the MCA Department Building, no button (" + lab + ")",
                lab.startsWith("Estimate from records: not enough data") && lab.endsWith("visible=false"));
    }

    static void institutionActions() throws Exception {
        InstitutionPanel panel = (InstitutionPanel) screen("Institution");
        onEdt(() -> { frame.showScreen("Institution"); return null; });
        check("institution form shows RNSIT", onEdt(() -> ((JTextField) field(panel, "nameField")).getText())
                .equals("RNS Institute of Technology (RNSIT)"));
        onEdt(() -> { setText(panel, "emailField", "nobody"); return null; });
        String msg = clickAndAnswer(button(panel, "Save profile"), "OK");
        check("invalid e-mail -> warning (" + msg + ")", msg.contains("not a valid address"));
        onEdt(() -> {
            setText(panel, "nameField", "Sunrise Public School");
            setText(panel, "locationField", "Lake Road, Pune");
            setText(panel, "emailField", "office@sunrise.example");
            return null;
        });
        msg = clickAndAnswer(button(panel, "Save profile"), "OK");
        check("institution saved -> confirmation", msg.contains("Institution profile saved."));
        String planningSubtitle = onEdt(() -> {
            frame.showScreen("Smart Water Planning");
            return ((JLabel) field(field(screen("Smart Water Planning"), "header"), "subtitleLabel")).getText();
        });
        check("the new name appears on the planning screen", planningSubtitle.startsWith("Sunrise Public School"));
        String reportSummary = onEdt(() -> {
            frame.showScreen("Reports");
            ReportsPanel r = (ReportsPanel) screen("Reports");
            @SuppressWarnings("unchecked")
            JComboBox<ReportService.Type> t = (JComboBox<ReportService.Type>) field(r, "typeCombo");
            t.setSelectedItem(ReportService.Type.RESERVE_OPTIMISATION);
            String text = ((javax.swing.JTextArea) field(r, "summaryText")).getText();
            t.setSelectedIndex(0);
            return text;
        });
        check("...and in the reserve report", reportSummary.startsWith("Sunrise Public School"));
    }

    static void rainfallAndUsageActions() throws Exception {
        RainfallPanel rain = (RainfallPanel) screen("Rainfall");
        onEdt(() -> { frame.showScreen("Rainfall"); return null; });
        String preview = onEdt(() -> {
            selectTank(rain, "Central Library");
            setText(rain, "rainfallField", "50");
            return ((JLabel) field(rain, "previewLabel")).getText();
        });
        // 50 mm x 800 m2 x 0.85 = 34,000 L
        check("rainfall preview while typing: 34,000.00 L (" + preview + ")", preview.contains("34,000.00 L"));

        onEdt(() -> { setText(rain, "dateField", "2026-12-20"); return null; });
        String msg = clickAndAnswer(button(rain, "Record rainfall"), "OK");
        check("record rainfall -> summary with overflow", msg.contains("Rainfall recorded.") && msg.contains("Overflow"));
        check("rainfall table now has 341 rows", rows("Rainfall") == 341);

        WaterUsagePanel use = (WaterUsagePanel) screen("Water Usage");
        onEdt(() -> { frame.showScreen("Water Usage"); return null; });
        String available = onEdt(() -> {
            selectTank(use, "Central Library");
            return ((JLabel) field(use, "availableLabel")).getText();
        });
        check("water available after the rain: 10,000.00 L (" + available + ")", "10,000.00 L".equals(available));
        onEdt(() -> {
            setText(use, "dateField", "2026-12-21");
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
        check("dashboard reflects the new records (consumed 2,306,900 L)",
                "2,306,900 L".equals(text(screen("Dashboard"), "consumed")));
        String libraryStatus = onEdt(() -> {
            frame.showScreen("Smart Water Planning");
            return field(screen("Smart Water Planning"), "service") instanceof com.rainwater.service.PlanningService p
                    ? p.analyseInstitution().buildings().stream()
                        .filter(r -> r.building().name().equals("Central Library")).findFirst().orElseThrow()
                        .status().toString() : "";
        });
        // 8,500 L stored against a 4,000 L reserve: 4,500 L above it (more than 10 %), so now a surplus
        check("planning follows the new records: Central Library now has a surplus", "Surplus available".equals(libraryStatus));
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
        return clickAndAnswer((Runnable) button::doClick, answer);
    }

    static String clickAndAnswer(Runnable action, String answer) throws Exception {
        SwingUtilities.invokeLater(action);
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

    /** The row of the table whose "Name" column (1) holds the given building. */
    static int rowOf(JTable table, String name) {
        for (int r = 0; r < table.getRowCount(); r++) {
            if (name.equals(table.getValueAt(r, 1))) {
                return r;
            }
        }
        throw new IllegalStateException("no row for " + name);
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
