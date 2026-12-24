package com.rainwater.ui;

import com.rainwater.model.Building;
import com.rainwater.service.BuildingService;
import com.rainwater.service.ServiceException;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;

/** Screen to add, edit and delete buildings. */
public class BuildingPanel extends RefreshablePanel {

    private final BuildingService service = new BuildingService();

    private final JTextField nameField = new JTextField(25);
    private final JTextField addressField = new JTextField(25);
    private final JTextField roofField = new JTextField(10);
    private final DefaultTableModel model = UiUtil.tableModel("ID", "Name", "Address", "Roof area (m²)");
    private final JTable table = new JTable(model);
    private List<Building> buildings = new ArrayList<>();

    public BuildingPanel() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        add(UiUtil.title("Buildings"), BorderLayout.NORTH);

        JPanel form = UiUtil.newForm();
        UiUtil.addRow(form, 0, "Building name *", nameField);
        UiUtil.addRow(form, 1, "Address", addressField);
        UiUtil.addRow(form, 2, "Roof area (m²) *", roofField);

        JButton add = new JButton("Add building");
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
        top.add(UiUtil.hint("Select a row in the table to edit or delete it. Deleting a building also deletes "
                + "its installations and all their records."), BorderLayout.SOUTH);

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
