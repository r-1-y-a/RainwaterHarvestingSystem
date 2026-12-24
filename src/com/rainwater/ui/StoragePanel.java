package com.rainwater.ui;

import com.rainwater.model.Installation;
import com.rainwater.model.StorageRecord;
import com.rainwater.service.InstallationService;
import com.rainwater.service.ServiceException;
import com.rainwater.service.StorageService;

import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;

/** Screen that shows the current level of a tank and its full storage history. */
public class StoragePanel extends RefreshablePanel {

    private final StorageService service = new StorageService();
    private final InstallationService installationService = new InstallationService();

    private final JComboBox<Installation> installationCombo = new JComboBox<>();
    private final JLabel capacityLabel = new JLabel("-");
    private final JLabel storedLabel = new JLabel("-");
    private final JLabel remainingLabel = new JLabel("-");
    private final JProgressBar bar = new JProgressBar(0, 100);
    private final DefaultTableModel model = UiUtil.tableModel("ID", "Date", "Stored after change (L)", "What happened");
    private final JTable table = new JTable(model);

    public StoragePanel() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        add(UiUtil.title("Storage Monitoring"), BorderLayout.NORTH);

        JPanel chooser = new JPanel(new FlowLayout(FlowLayout.LEFT));
        chooser.add(new JLabel("Installation:"));
        chooser.add(installationCombo);

        for (JLabel l : new JLabel[]{capacityLabel, storedLabel, remainingLabel}) {
            l.setFont(l.getFont().deriveFont(Font.BOLD, 16f));
        }
        JPanel figures = new JPanel(new GridLayout(3, 2, 10, 4));
        figures.add(new JLabel("Tank capacity:"));
        figures.add(capacityLabel);
        figures.add(new JLabel("Currently stored:"));
        figures.add(storedLabel);
        figures.add(new JLabel("Remaining capacity:"));
        figures.add(remainingLabel);
        JPanel figureWrap = new JPanel(new FlowLayout(FlowLayout.LEFT));
        figureWrap.add(figures);

        bar.setStringPainted(true);
        bar.setForeground(UiUtil.PRIMARY);

        JPanel top = new JPanel(new BorderLayout(0, 6));
        top.add(chooser, BorderLayout.NORTH);
        top.add(figureWrap, BorderLayout.CENTER);
        top.add(bar, BorderLayout.SOUTH);

        JPanel historyPanel = new JPanel(new BorderLayout(0, 4));
        historyPanel.add(UiUtil.hint("Storage history (newest first). Each rainfall or withdrawal adds a new "
                + "entry; old entries are never changed."), BorderLayout.NORTH);
        historyPanel.add(UiUtil.scrollTable(table), BorderLayout.CENTER);

        JPanel center = new JPanel(new BorderLayout(0, 10));
        center.add(top, BorderLayout.NORTH);
        center.add(historyPanel, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);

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
            bar.setValue(0);
            bar.setString("No installations yet");
            model.setRowCount(0);
            return;
        }
        try {
            StorageService.TankStatus s = service.getStatus(inst.id());
            capacityLabel.setText(UiUtil.liters(s.capacityLiters()));
            storedLabel.setText(UiUtil.liters(s.storedLiters()));
            remainingLabel.setText(UiUtil.liters(s.remainingLiters()));
            bar.setValue((int) Math.round(s.utilisationPercent()));
            bar.setString(String.format("%.1f %% full", s.utilisationPercent()));

            List<Object[]> rows = new ArrayList<>();
            for (StorageRecord r : service.getHistory(inst.id())) {
                rows.add(new Object[]{r.id(), r.recordDate(), r.storedLiters(), r.note()});
            }
            UiUtil.fill(model, rows);
        } catch (ServiceException e) {
            UiUtil.error(this, e.getMessage());
        }
    }
}
