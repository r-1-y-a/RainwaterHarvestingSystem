package com.rainwater.ui;

import com.rainwater.model.Installation;
import com.rainwater.model.StorageRecord;
import com.rainwater.service.InstallationService;
import com.rainwater.service.ServiceException;
import com.rainwater.service.StorageService;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Screen that shows the current level of a tank and its full storage history. */
public class StoragePanel extends RefreshablePanel {

    private final StorageService service = new StorageService();
    private final InstallationService installationService = new InstallationService();

    private final JComboBox<Installation> installationCombo = Theme.combo(new JComboBox<>(), 300);
    private final JLabel capacityLabel = UiUtil.valueLabel("-", 24);
    private final JLabel storedLabel = UiUtil.valueLabel("-", 24);
    private final JLabel remainingLabel = UiUtil.valueLabel("-", 24);
    private final JLabel percentLabel = Theme.label(" ", Theme.serif(Font.ITALIC, 14), Theme.MUTED);
    private final Gauge gauge = new Gauge();
    private final DefaultTableModel model = UiUtil.tableModel("ID", "Date", "Stored after change (L)", "What happened");
    private final JTable table = new FitTable(model);

    public StoragePanel() {
        JPanel chooser = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        chooser.setOpaque(false);
        JLabel which = Theme.label("Installation", Theme.sans(Font.PLAIN, 13), Theme.CHARCOAL);
        chooser.add(which);
        chooser.add(Box.createHorizontalStrut(14));
        chooser.add(installationCombo);

        JPanel figures = new JPanel(new GridLayout(1, 3, 40, 0));
        figures.setOpaque(false);
        figures.add(UiUtil.stat("Tank capacity", capacityLabel));
        figures.add(UiUtil.stat("Currently stored", storedLabel));
        figures.add(UiUtil.stat("Remaining capacity", remainingLabel));

        JPanel gaugeBlock = new JPanel(new BorderLayout(0, 6));
        gaugeBlock.setOpaque(false);
        gaugeBlock.add(gauge, BorderLayout.CENTER);
        gaugeBlock.add(percentLabel, BorderLayout.SOUTH);

        PaperPanel card = UiUtil.formCard("Tank level", chooser, UiUtil.leftAligned(figures), gaugeBlock);

        JPanel history = new JPanel(new BorderLayout(0, 8));
        history.setOpaque(false);
        JPanel historyTop = new JPanel();
        historyTop.setOpaque(false);
        historyTop.setLayout(new BoxLayout(historyTop, BoxLayout.Y_AXIS));
        JLabel title = UiUtil.section("History");
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel note = UiUtil.hint("Newest first. Every rainfall or withdrawal adds a new entry; old entries are never changed.");
        note.setAlignmentX(Component.LEFT_ALIGNMENT);
        historyTop.add(title);
        historyTop.add(Box.createVerticalStrut(2));
        historyTop.add(note);
        history.add(historyTop, BorderLayout.NORTH);
        history.add(UiUtil.scrollTable(table), BorderLayout.CENTER);

        JPanel center = new JPanel(new BorderLayout(0, 18));
        center.setOpaque(false);
        center.add(card, BorderLayout.NORTH);
        center.add(history, BorderLayout.CENTER);
        UiUtil.page(this, new PageHeader("Storage Monitoring", "How full each tank is, and how it got there.",
                false), center);

        installationCombo.addActionListener(e -> showSelected());
    }

    @Override
    public void refresh() {
        try {
            Installation previous = (Installation) installationCombo.getSelectedItem();
            installationCombo.removeAllItems();
            for (Installation i : installationService.getAll()) {
                installationCombo.addItem(i);
                if (previous != null && previous.id() == i.id()) {
                    installationCombo.setSelectedItem(i);
                }
            }
        } catch (ServiceException e) {
            UiUtil.error(this, e.getMessage());
        }
        showSelected();
    }

    private void showSelected() {
        Installation inst = (Installation) installationCombo.getSelectedItem();
        if (inst == null) {
            capacityLabel.setText("-");
            storedLabel.setText("-");
            remainingLabel.setText("-");
            gauge.setFraction(0);
            percentLabel.setText("No installations yet");
            model.setRowCount(0);
            return;
        }
        try {
            StorageService.TankStatus s = service.getStatus(inst.id());
            capacityLabel.setText(UiUtil.liters(s.capacityLiters()));
            storedLabel.setText(UiUtil.liters(s.storedLiters()));
            remainingLabel.setText(UiUtil.liters(s.remainingLiters()));
            gauge.setFraction(s.utilisationPercent() / 100.0);
            percentLabel.setText(String.format(Locale.US, "%.1f%% full", s.utilisationPercent())
                    + (s.utilisationPercent() >= 95 ? "  ·  nearly full: more rain would overflow" : ""));

            List<Object[]> rows = new ArrayList<>();
            for (StorageRecord r : service.getHistory(inst.id())) {
                rows.add(new Object[]{r.id(), r.recordDate(), r.storedLiters(), r.note()});
            }
            UiUtil.fill(model, rows);
            UiUtil.fitColumns(table);
        } catch (ServiceException e) {
            UiUtil.error(this, e.getMessage());
        }
    }
}
