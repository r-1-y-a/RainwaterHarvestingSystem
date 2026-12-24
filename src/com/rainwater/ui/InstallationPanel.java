package com.rainwater.ui;

import com.rainwater.model.Building;
import com.rainwater.model.Installation;
import com.rainwater.service.BuildingService;
import com.rainwater.service.InstallationService;
import com.rainwater.service.ServiceException;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Screen to register, edit and delete harvesting installations. */
public class InstallationPanel extends RefreshablePanel {

    private final InstallationService service = new InstallationService();
    private final BuildingService buildingService = new BuildingService();

    private final JComboBox<Building> buildingCombo = new JComboBox<>();
    private final JTextField capacityField = new JTextField(12);
    private final JTextField coefficientField = new JTextField("0.80", 6);
    private final JTextField dateField = new JTextField(LocalDate.now().toString(), 10);
    private final JComboBox<String> statusCombo = new JComboBox<>(
            new String[]{Installation.ACTIVE, Installation.INACTIVE});
    private final DefaultTableModel model = UiUtil.tableModel("ID", "Building", "Tank capacity (L)",
            "Runoff coefficient", "Installed on", "Status");
    private final JTable table = new JTable(model);
    private List<Installation> installations = new ArrayList<>();

    public InstallationPanel() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        add(UiUtil.title("Installations"), BorderLayout.NORTH);

        JPanel form = UiUtil.newForm();
        UiUtil.addRow(form, 0, "Building *", buildingCombo);
        UiUtil.addRow(form, 1, "Tank capacity (L) *", capacityField);
        UiUtil.addRow(form, 2, "Runoff coefficient (0-1) *", coefficientField);
        UiUtil.addRow(form, 3, "Installation date (yyyy-MM-dd) *", dateField);
        UiUtil.addRow(form, 4, "Status", statusCombo);

        JButton add = new JButton("Add installation");
        JButton update = new JButton("Update selected");
        JButton delete = new JButton("Delete selected");
        JButton clear = new JButton("Clear form");
        add.addActionListener(e -> onAdd());
        update.addActionListener(e -> onUpdate());
        delete.addActionListener(e -> onDelete());
        clear.addActionListener(e -> clearForm());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        buttons.add(add);
        buttons.add(update);
        buttons.add(delete);
        buttons.add(clear);

        JPanel top = new JPanel(new BorderLayout());
        JPanel formWrap = new JPanel(new FlowLayout(FlowLayout.LEFT));
        formWrap.add(form);
        top.add(formWrap, BorderLayout.NORTH);
        top.add(buttons, BorderLayout.CENTER);
        top.add(UiUtil.hint("Runoff coefficient: share of rain that reaches the tank (about 0.8 for a "
                + "tiled or metal roof). Rainfall can only be recorded for ACTIVE installations."),
                BorderLayout.SOUTH);

        JPanel center = new JPanel(new BorderLayout(0, 10));
        center.add(top, BorderLayout.NORTH);
        center.add(UiUtil.scrollTable(table), BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                fillFormFromSelection();
            }
        });
    }

    @Override
    public void refresh() {
        try {
            installations = service.getAll();
            Building previous = (Building) buildingCombo.getSelectedItem();
            buildingCombo.removeAllItems();
            for (Building b : buildingService.getAll()) {
                buildingCombo.addItem(b);
                if (previous != null && previous.id() == b.id()) {
                    buildingCombo.setSelectedItem(b);
                }
            }
        } catch (ServiceException e) {
            UiUtil.error(this, e.getMessage());
            return;
        }
        List<Object[]> rows = new ArrayList<>();
        for (Installation i : installations) {
            rows.add(new Object[]{i.id(), i.buildingName(), i.tankCapacityLiters(), i.runoffCoefficient(),
                    i.installDate(), i.status()});
        }
        UiUtil.fill(model, rows);
    }

    private Installation selected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= installations.size()) {
            UiUtil.error(this, "Select an installation in the table first.");
            return null;
        }
        return installations.get(row);
    }

    private void fillFormFromSelection() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= installations.size()) {
            return;
        }
        Installation i = installations.get(row);
        for (int k = 0; k < buildingCombo.getItemCount(); k++) {
            if (buildingCombo.getItemAt(k).id() == i.buildingId()) {
                buildingCombo.setSelectedIndex(k);
            }
        }
        capacityField.setText(String.valueOf(i.tankCapacityLiters()));
        coefficientField.setText(String.valueOf(i.runoffCoefficient()));
        dateField.setText(i.installDate().toString());
        statusCombo.setSelectedItem(i.status());
    }

    private void clearForm() {
        table.clearSelection();
        capacityField.setText("");
        coefficientField.setText("0.80");
        dateField.setText(LocalDate.now().toString());
        statusCombo.setSelectedItem(Installation.ACTIVE);
    }

    private Building selectedBuilding() {
        Building b = (Building) buildingCombo.getSelectedItem();
        if (b == null) {
            UiUtil.error(this, "Please add a building first (Buildings screen).");
        }
        return b;
    }

    private void onAdd() {
        Building b = selectedBuilding();
        if (b == null) {
            return;
        }
        try {
            service.add(b.id(), capacityField.getText(), coefficientField.getText(), dateField.getText(),
                    (String) statusCombo.getSelectedItem());
            UiUtil.info(this, "Installation added.");
            clearForm();
            refresh();
        } catch (ServiceException e) {
            UiUtil.error(this, e.getMessage());
        }
    }

    private void onUpdate() {
        Installation i = selected();
        Building b = selectedBuilding();
        if (i == null || b == null) {
            return;
        }
        try {
            service.update(i.id(), b.id(), capacityField.getText(), coefficientField.getText(),
                    dateField.getText(), (String) statusCombo.getSelectedItem());
            UiUtil.info(this, "Installation updated.");
            refresh();
        } catch (ServiceException e) {
            UiUtil.error(this, e.getMessage());
        }
    }

    private void onDelete() {
        Installation i = selected();
        if (i == null) {
            return;
        }
        if (!UiUtil.confirm(this, "Delete " + i.label() + "?\nThis will also permanently delete all its "
                + "rainfall, storage and water records.")) {
            return;
        }
        try {
            service.delete(i.id());
            UiUtil.info(this, "Installation deleted.");
            clearForm();
            refresh();
        } catch (ServiceException e) {
            UiUtil.error(this, e.getMessage());
        }
    }
}
