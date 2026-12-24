package com.rainwater.ui;

import com.rainwater.model.Installation;
import com.rainwater.model.WaterRecord;
import com.rainwater.service.InstallationService;
import com.rainwater.service.ServiceException;
import com.rainwater.service.StorageService;
import com.rainwater.service.WaterUsageService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Screen to record water withdrawals and see the usage history. */
public class WaterUsagePanel extends RefreshablePanel {

    private final WaterUsageService service = new WaterUsageService();
    private final InstallationService installationService = new InstallationService();
    private final StorageService storageService = new StorageService();

    private final JComboBox<Installation> installationCombo = new JComboBox<>();
    private final JLabel availableLabel = new JLabel(" ");
    private final JTextField dateField = new JTextField(LocalDate.now().toString(), 10);
    private final JTextField quantityField = new JTextField(10);
    private final JComboBox<String> purposeCombo = new JComboBox<>(WaterUsageService.COMMON_PURPOSES);
    private final DefaultTableModel model = UiUtil.tableModel("ID", "Date", "Installation", "Quantity (L)", "Purpose");
    private final JTable table = new JTable(model);

    public WaterUsagePanel() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        add(UiUtil.title("Water Usage"), BorderLayout.NORTH);

        purposeCombo.setEditable(true); // the user may type any other purpose
        availableLabel.setForeground(UiUtil.PRIMARY);

        JPanel form = UiUtil.newForm();
        UiUtil.addRow(form, 0, "Installation *", installationCombo);
        UiUtil.addRow(form, 1, "Water available", availableLabel);
        UiUtil.addRow(form, 2, "Date (yyyy-MM-dd) *", dateField);
        UiUtil.addRow(form, 3, "Quantity used (L) *", quantityField);
        UiUtil.addRow(form, 4, "Purpose *", purposeCombo);

        JButton save = new JButton("Record withdrawal");
        save.addActionListener(e -> onWithdraw());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        buttons.add(save);

        JPanel formWrap = new JPanel(new FlowLayout(FlowLayout.LEFT));
        formWrap.add(form);
        JPanel top = new JPanel(new BorderLayout());
        top.add(formWrap, BorderLayout.NORTH);
        top.add(buttons, BorderLayout.CENTER);

        JPanel center = new JPanel(new BorderLayout(0, 10));
        center.add(top, BorderLayout.NORTH);
        center.add(UiUtil.scrollTable(table), BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);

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
