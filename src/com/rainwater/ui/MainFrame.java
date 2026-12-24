package com.rainwater.ui;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.plaf.basic.BasicButtonUI;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.util.LinkedHashMap;
import java.util.Map;

/** The main window: a navigation sidebar on the left and the selected screen on the right. */
public class MainFrame extends JFrame {

    private static final Color NAV_NORMAL = UiUtil.PRIMARY_DARK;
    private static final Color NAV_SELECTED = UiUtil.PRIMARY;

    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final Map<String, RefreshablePanel> screens = new LinkedHashMap<>();
    private final Map<String, JButton> navButtons = new LinkedHashMap<>();

    public MainFrame() {
        super("Rainwater Harvesting Management System");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        screens.put("Dashboard", new DashboardPanel());
        screens.put("Buildings", new BuildingPanel());
        screens.put("Installations", new InstallationPanel());
        screens.put("Rainfall", new RainfallPanel());
        screens.put("Storage", new StoragePanel());
        screens.put("Water Usage", new WaterUsagePanel());
        screens.put("Reports", new ReportsPanel());

        JPanel sidebar = new JPanel();
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBackground(NAV_NORMAL);
        sidebar.setPreferredSize(new Dimension(190, 0));

        JLabel appName = new JLabel("<html><b>Rainwater<br>Harvesting</b></html>");
        appName.setForeground(Color.WHITE);
        appName.setFont(appName.getFont().deriveFont(18f));
        appName.setBorder(BorderFactory.createEmptyBorder(18, 16, 18, 16));
        appName.setAlignmentX(LEFT_ALIGNMENT);
        sidebar.add(appName);

        for (Map.Entry<String, RefreshablePanel> entry : screens.entrySet()) {
            String name = entry.getKey();
            content.add(entry.getValue(), name);
            JButton button = navButton(name);
            navButtons.put(name, button);
            sidebar.add(button);
        }
        sidebar.add(Box.createVerticalGlue());

        JLabel sdg = new JLabel("<html>SDG 6<br>Clean Water and<br>Sanitation</html>");
        sdg.setForeground(new Color(0xA9CBE0));
        sdg.setFont(sdg.getFont().deriveFont(Font.PLAIN, 12f));
        sdg.setBorder(BorderFactory.createEmptyBorder(10, 16, 16, 16));
        sdg.setAlignmentX(LEFT_ALIGNMENT);
        sidebar.add(sdg);

        content.setBackground(UiUtil.BACKGROUND);
        add(sidebar, BorderLayout.WEST);
        add(content, BorderLayout.CENTER);

        setMinimumSize(new Dimension(950, 620));
        setSize(1150, 720);
        setLocationRelativeTo(null);
        showScreen("Dashboard");
    }

    private JButton navButton(String name) {
        JButton button = new JButton(name);
        button.setUI(new BasicButtonUI()); // lets us control colours on every operating system
        button.setOpaque(true);
        button.setFocusPainted(false);
        button.setForeground(Color.WHITE);
        button.setBackground(NAV_NORMAL);
        button.setFont(button.getFont().deriveFont(Font.PLAIN, 15f));
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setBorder(BorderFactory.createEmptyBorder(11, 16, 11, 16));
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        button.setAlignmentX(LEFT_ALIGNMENT);
        button.addActionListener(e -> showScreen(name));
        return button;
    }

    /** Reloads the data of a screen and brings it to the front. */
    private void showScreen(String name) {
        screens.get(name).refresh();
        cards.show(content, name);
        navButtons.forEach((n, b) -> b.setBackground(n.equals(name) ? NAV_SELECTED : NAV_NORMAL));
    }
}
