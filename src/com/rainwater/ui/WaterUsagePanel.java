package com.rainwater.ui;

import com.rainwater.model.Installation;
import com.rainwater.model.WaterRecord;
import com.rainwater.service.InstallationService;
import com.rainwater.service.ServiceException;
import com.rainwater.service.StorageService;
import com.rainwater.service.WaterUsageService;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Font;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Screen to record water withdrawals and see the usage history. */
public class WaterUsagePanel extends RefreshablePanel {

    private final WaterUsageService service = new WaterUsageService();
    private final InstallationService installationService = new InstallationService();
    private final StorageService storageService = new StorageService();

    private final JComboBox<Installation> installationCombo = Theme.combo(new JComboBox<>(), 300);
    private final JLabel availableLabel = Theme.label(" ", Theme.serif(Font.PLAIN, 18), Theme.FOREST);
    private final JTextField dateField = Theme.field(LocalDate.now().toString(), 10);
    private final JTextField quantityField = Theme.field(10);
    private final JComboBox<String> purposeCombo = Theme.combo(new JComboBox<>(WaterUsageService.COMMON_PURPOSES), 220);
    private final DefaultTableModel model = UiUtil.tableModel("ID", "Date", "Installation", "Quantity (L)", "Purpose");
    private final JTable table = new FitTable(model);

    public WaterUsagePanel() {
        purposeCombo.setEditable(true); // the user may type any other purpose

        JPanel form = UiUtil.newForm();
        UiUtil.addRow(form, 0, "Installation *", installationCombo);
        UiUtil.addRow(form, 1, "Water available", availableLabel);
        UiUtil.addRow(form, 2, "Date (yyyy-MM-dd) *", dateField);
        UiUtil.addRow(form, 3, "Quantity used (L) *", quantityField);
        UiUtil.addRow(form, 4, "Purpose *", purposeCombo);

        JButton save = Theme.primaryButton("Record withdrawal");
        save.addActionListener(e -> onWithdraw());

        PaperPanel card = UiUtil.formCard("Record a withdrawal", UiUtil.leftAligned(form), UiUtil.buttonRow(save),
                UiUtil.hint("You cannot draw more water than the tank holds. Choose a purpose or type your own."));

        JPanel center = new JPanel(new BorderLayout(0, 18));
        center.setOpaque(false);
        center.add(card, BorderLayout.NORTH);
        center.add(UiUtil.scrollTable(table), BorderLayout.CENTER);
        UiUtil.page(this, new PageHeader("Water Usage", "Every litre drawn from the tanks, and what it was for.",
                false), center);

        installationCombo.addActionListener(e -> updateAvailable());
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
            List<Object[]> rows = new ArrayList<>();
            for (WaterRecord w : service.getAll()) {
                rows.add(new Object[]{w.id(), w.withdrawalDate(), w.installationLabel(), w.quantityLiters(),
                        w.purpose()});
            }
            UiUtil.fill(model, rows);
            UiUtil.fitColumns(table);
        } catch (ServiceException e) {
            UiUtil.error(this, e.getMessage());
        }
        updateAvailable();
    }

    private void updateAvailable() {
        Installation inst = (Installation) installationCombo.getSelectedItem();
        if (inst == null) {
            availableLabel.setText("-");
            return;
        }
        try {
            availableLabel.setText(UiUtil.liters(storageService.getStatus(inst.id()).storedLiters()));
        } catch (ServiceException e) {
            availableLabel.setText("-");
        }
    }

    private void onWithdraw() {
        Installation inst = (Installation) installationCombo.getSelectedItem();
        if (inst == null) {
            UiUtil.error(this, "Select an installation first.");
            return;
        }
        try {
            Object purpose = purposeCombo.getEditor().getItem();
            service.withdraw(inst.id(), dateField.getText(), quantityField.getText(),
                    purpose == null ? "" : purpose.toString());
            UiUtil.info(this, "Withdrawal recorded.");
            quantityField.setText("");
            refresh();
        } catch (ServiceException e) {
            UiUtil.error(this, e.getMessage());
        }
    }
}
