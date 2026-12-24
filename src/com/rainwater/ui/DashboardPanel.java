package com.rainwater.ui;

import com.rainwater.model.ReportTable;
import com.rainwater.service.DashboardService;
import com.rainwater.service.ReportService;
import com.rainwater.service.ServiceException;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.Locale;

/** The home screen: six totals and the current state of every tank. */
public class DashboardPanel extends RefreshablePanel {

    private final DashboardService service = new DashboardService();
    private final ReportService reportService = new ReportService();

    private final JLabel buildings = valueLabel();
    private final JLabel installations = valueLabel();
    private final JLabel collected = valueLabel();
    private final JLabel stored = valueLabel();
    private final JLabel consumed = valueLabel();
    private final JLabel overflow = valueLabel();
    private final JTable tankTable = new JTable();

    public DashboardPanel() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        add(UiUtil.title("Dashboard"), BorderLayout.NORTH);

        JPanel cards = new JPanel(new GridLayout(2, 3, 12, 12));
        cards.add(card("Registered buildings", buildings));
        cards.add(card("Active installations", installations));
        cards.add(card("Estimated water collected", collected));
        cards.add(card("Currently stored", stored));
        cards.add(card("Water consumed", consumed));
        cards.add(card("Overflow (lost water)", overflow));

        JPanel tanks = new JPanel(new BorderLayout(0, 4));
        JLabel heading = new JLabel("Tank status");
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, 15f));
        tanks.add(heading, BorderLayout.NORTH);
        tanks.add(UiUtil.scrollTable(tankTable), BorderLayout.CENTER);

        JPanel center = new JPanel(new BorderLayout(0, 15));
        center.add(cards, BorderLayout.NORTH);
        center.add(tanks, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);
    }

    @Override
    public void refresh() {
        try {
            DashboardService.Summary s = service.getSummary();
            buildings.setText(String.valueOf(s.buildings()));
            installations.setText(String.valueOf(s.activeInstallations()));
            collected.setText(UiUtil.liters(s.collectedLiters()));
            stored.setText(UiUtil.liters(s.storedLiters()));
            consumed.setText(UiUtil.liters(s.consumedLiters()));
            overflow.setText(UiUtil.liters(s.overflowLiters()));

            ReportTable tanks = reportService.run(ReportService.Type.TANK_UTILISATION, "", "");
            DefaultTableModel model = UiUtil.tableModel(tanks.columns());
            UiUtil.fill(model, tanks.rows());
            tankTable.setModel(model);
        } catch (ServiceException e) {
            UiUtil.error(this, e.getMessage());
        }
    }

    private static JLabel valueLabel() {
        JLabel label = new JLabel("-");
        label.setFont(label.getFont().deriveFont(Font.BOLD, 24f));
        label.setForeground(UiUtil.PRIMARY_DARK);
        return label;
    }

    private static JPanel card(String caption, JLabel value) {
        JPanel card = new JPanel(new BorderLayout(0, 6));
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xC9D8E2)),
                BorderFactory.createEmptyBorder(14, 16, 14, 16)));
        JLabel title = new JLabel(caption.toUpperCase(Locale.ROOT));
        title.setForeground(Color.GRAY);
        title.setFont(title.getFont().deriveFont(Font.PLAIN, 11f));
        card.add(title, BorderLayout.NORTH);
        card.add(value, BorderLayout.CENTER);
        return card;
    }
}
