package com.rainwater.ui;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.LinkedHashMap;
import java.util.Map;

/** The main window: a forest-green sidebar with the navigation, and the selected screen beside it. */
public class MainFrame extends JFrame {

    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final Map<String, RefreshablePanel> screens = new LinkedHashMap<>();
    private final Map<String, NavButton> navButtons = new LinkedHashMap<>();

    public MainFrame() {
        super("Rainwater Harvesting Management System");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setIconImage(Icons.appImage());
        setLayout(new BorderLayout());

        screens.put("Dashboard", new DashboardPanel());
        screens.put("Smart Water Planning", new PlanningPanel());
        screens.put("Buildings", new BuildingPanel());
        screens.put("Installations", new InstallationPanel());
        screens.put("Rainfall", new RainfallPanel());
        screens.put("Storage", new StoragePanel());
        screens.put("Water Usage", new WaterUsagePanel());
        screens.put("Reports", new ReportsPanel());
        screens.put("Institution", new InstitutionPanel());

        Map<String, Icons.Painter> icons = new LinkedHashMap<>();
        icons.put("Dashboard", Icons.DASHBOARD);
        icons.put("Smart Water Planning", Icons.PLANNING);
        icons.put("Buildings", Icons.BUILDINGS);
        icons.put("Installations", Icons.INSTALLATIONS);
        icons.put("Rainfall", Icons.RAINFALL);
        icons.put("Storage", Icons.STORAGE);
        icons.put("Water Usage", Icons.WATER_USE);
        icons.put("Reports", Icons.REPORTS);
        icons.put("Institution", Icons.INSTITUTION);

        Sidebar sidebar = new Sidebar();
        sidebar.add(new Brand());
        sidebar.add(Box.createVerticalStrut(14));
        for (Map.Entry<String, RefreshablePanel> entry : screens.entrySet()) {
            String name = entry.getKey();
            content.add(entry.getValue(), name);
            NavButton button = new NavButton(name, icons.get(name));
            button.addActionListener(e -> showScreen(name));
            navButtons.put(name, button);
            sidebar.add(button);
        }
        sidebar.add(Box.createVerticalGlue());

        JLabel sdg = new JLabel("<html><span style='font-size:11px'>SDG 6</span><br>Clean water and sanitation</html>");
        sdg.setForeground(Theme.SAND);
        sdg.setFont(Theme.serif(Font.ITALIC, 13));
        sdg.setBorder(BorderFactory.createEmptyBorder(10, 26, 22, 20));
        sdg.setAlignmentX(LEFT_ALIGNMENT);
        sidebar.add(sdg);

        content.setBackground(Theme.PARCHMENT);
        add(sidebar, BorderLayout.WEST);
        add(content, BorderLayout.CENTER);

        setMinimumSize(new Dimension(1020, 660));
        java.awt.Rectangle screen = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setSize(Math.min(1240, screen.width - 20), Math.min(780, screen.height - 20));
        setLocationRelativeTo(null);
        showScreen("Dashboard");
    }

    /** Reloads the data of a screen and brings it to the front. Package-private for the UI tests. */
    void showScreen(String name) {
        // dismiss any tooltip left over from the previous screen
        javax.swing.ToolTipManager.sharedInstance().setEnabled(false);
        javax.swing.ToolTipManager.sharedInstance().setEnabled(true);
        screens.get(name).open();
        cards.show(content, name);
        navButtons.forEach((n, b) -> b.setCurrent(n.equals(name)));
    }

    /** The green column on the left, with a faint ripple and sprig drawn near its foot. */
    private static final class Sidebar extends JPanel {
        Sidebar() {
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setBackground(Theme.FOREST);
            setPreferredSize(new Dimension(232, 0));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D) g0.create();
            Motifs.aa(g);
            int w = getWidth();
            int h = getHeight();
            Motifs.ripple(g, w / 2.0 - 20, h - 74, 92, Theme.alpha(Theme.SAGE, 85), 1.2f);
            Motifs.sprig(g, w - 40, h - 20, 150, Theme.alpha(Theme.SAGE, 75), Theme.alpha(Theme.SAGE, 60));
            g.dispose();
        }
    }

    /** The name of the application at the top of the sidebar. */
    private static final class Brand extends JComponent {
        Brand() {
            setPreferredSize(new Dimension(232, 100));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 100));
            setAlignmentX(LEFT_ALIGNMENT);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Motifs.aa(g);
            g.setColor(Theme.TERRACOTTA);
            g.fill(Motifs.dropShape(40, 28, 30));
            g.setColor(Theme.PARCHMENT);
            g.setFont(Theme.serif(Font.ITALIC, 28));
            g.drawString("Rainwater", 62, 54);
            g.setColor(Theme.SAGE);
            g.setFont(Theme.caps(10.5f));
            g.drawString("HARVESTING SYSTEM", 64, 74);
            Motifs.wobbleLine(g, 26, getWidth() - 26, 92, 0.8, Theme.alpha(Theme.SAGE, 120));
            g.dispose();
        }
    }

    /** A navigation entry: a line icon and a label; the current one gets a terracotta marker. */
    private static final class NavButton extends JButton {
        private final Icons.Painter painter;
        private boolean current;

        NavButton(String text, Icons.Painter painter) {
            super(text);
            this.painter = painter;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setPreferredSize(new Dimension(232, 46));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
            setAlignmentX(LEFT_ALIGNMENT);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setFont(Theme.sans(Font.PLAIN, 15));
        }

        void setCurrent(boolean value) {
            current = value;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Motifs.aa(g);
            int w = getWidth();
            int h = getHeight();
            if (current) {
                g.setColor(Theme.FOREST_LIGHT);
                g.fillRect(0, 0, w, h);
                g.setColor(Theme.TERRACOTTA);
                g.fillRect(0, 8, 4, h - 16);
            } else if (getModel().isRollover()) {
                g.setColor(Theme.mix(Theme.FOREST, Theme.PARCHMENT, 0.06f));
                g.fillRect(0, 0, w, h);
            }
            if (isFocusOwner() && !current) {
                // keyboard focus (Tab key): a faint outline, so the user can see where Enter/Space will go
                g.setColor(Theme.alpha(Theme.SAGE, 95));
                g.drawRect(6, 3, w - 13, h - 7);
            }
            Icons.draw(g, painter, 26, (h - 22) / 2.0, 22, current ? Theme.PARCHMENT : Theme.SAGE);
            g.setFont(current ? Theme.sans(Font.BOLD, 15) : getFont());
            FontMetrics fm = g.getFontMetrics();
            g.setColor(current ? Theme.PARCHMENT : Theme.mix(Theme.PARCHMENT, Theme.FOREST, 0.12f));
            g.drawString(getText(), 62, (h - fm.getHeight()) / 2 + fm.getAscent());
            g.dispose();
        }
    }
}
