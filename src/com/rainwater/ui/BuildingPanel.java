package com.rainwater.ui;

import com.rainwater.model.Building;
import com.rainwater.service.BuildingService;
import com.rainwater.service.ServiceException;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.util.ArrayList;
import java.util.List;

/** Screen to add, edit and delete buildings. */
public class BuildingPanel extends RefreshablePanel {

    private final BuildingService service = new BuildingService();

    private final JTextField nameField = Theme.field(26);
    private final JTextField addressField = Theme.field(26);
    private final JTextField roofField = Theme.field(10);
    private final DefaultTableModel model = UiUtil.tableModel("ID", "Name", "Address", "Roof area (m²)");
    private final JTable table = new JTable(model);
    private List<Building> buildings = new ArrayList<>();

    public BuildingPanel() {
        JPanel form = UiUtil.newForm();
        UiUtil.addRow(form, 0, "Building name *", nameField);
        UiUtil.addRow(form, 1, "Address", addressField);
        UiUtil.addRow(form, 2, "Roof area (m²) *", roofField);

        JButton add = Theme.primaryButton("Add building");
        JButton update = Theme.secondaryButton("Update selected");
        JButton delete = Theme.dangerButton("Delete selected");
        JButton clear = Theme.secondaryButton("Clear form");
        add.addActionListener(e -> onAdd());
        update.addActionListener(e -> onUpdate());
        delete.addActionListener(e -> onDelete());
        clear.addActionListener(e -> clearForm());

        PaperPanel card = UiUtil.formCard("Add or edit a building",
                UiUtil.leftAligned(form),
                UiUtil.buttonRow(add, update, delete, clear),
                UiUtil.hint("Pick a row below to edit or remove it. Deleting a building also removes its "
                        + "installations and all their records."));

        JPanel center = new JPanel(new BorderLayout(0, 18));
        center.setOpaque(false);
        center.add(card, BorderLayout.NORTH);
        center.add(UiUtil.scrollTable(table), BorderLayout.CENTER);
        UiUtil.page(this, new PageHeader("Buildings", "The roofs that catch the rain.", false), center);

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                fillFormFromSelection();
            }
        });
    }

    @Override
    public void refresh() {
        try {
            buildings = service.getAll();
        } catch (ServiceException e) {
            UiUtil.error(this, e.getMessage());
            return;
        }
        List<Object[]> rows = new ArrayList<>();
        for (Building b : buildings) {
            rows.add(new Object[]{b.id(), b.name(), b.address(), b.roofAreaSqm()});
        }
        UiUtil.fill(model, rows);
        UiUtil.fitColumns(table);
    }

    private Building selected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= buildings.size()) {
            UiUtil.error(this, "Select a building in the table first.");
            return null;
        }
        return buildings.get(row);
    }

    private void fillFormFromSelection() {
        int row = table.getSelectedRow();
        if (row >= 0 && row < buildings.size()) {
            Building b = buildings.get(row);
            nameField.setText(b.name());
            addressField.setText(b.address());
            roofField.setText(String.valueOf(b.roofAreaSqm()));
        }
    }

    private void clearForm() {
        table.clearSelection();
        nameField.setText("");
        addressField.setText("");
        roofField.setText("");
    }

    private void onAdd() {
        try {
            service.add(nameField.getText(), addressField.getText(), roofField.getText());
            UiUtil.info(this, "Building added.");
            clearForm();
            refresh();
        } catch (ServiceException e) {
            UiUtil.error(this, e.getMessage());
        }
    }

    private void onUpdate() {
        Building b = selected();
        if (b == null) {
            return;
        }
        try {
            service.update(b.id(), nameField.getText(), addressField.getText(), roofField.getText());
            UiUtil.info(this, "Building updated.");
            refresh();
        } catch (ServiceException e) {
            UiUtil.error(this, e.getMessage());
        }
    }

    private void onDelete() {
        Building b = selected();
        if (b == null) {
            return;
        }
        try {
            int count = service.countInstallations(b.id());
            String message = "Delete building '" + b.name() + "'?";
            if (count > 0) {
                message += "\nThis will also permanently delete its " + count
                        + " installation(s) and all their rainfall, storage and water records.";
            }
            if (!UiUtil.confirm(this, message)) {
                return;
            }
            service.delete(b.id());
            UiUtil.info(this, "Building deleted.");
            clearForm();
            refresh();
        } catch (ServiceException e) {
            UiUtil.error(this, e.getMessage());
        }
    }
}
