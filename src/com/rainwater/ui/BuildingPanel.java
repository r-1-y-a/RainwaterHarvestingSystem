package com.rainwater.ui;

import com.rainwater.model.Building;
import com.rainwater.service.BuildingService;
import com.rainwater.service.PlanningService;
import com.rainwater.service.ServiceException;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Font;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Screen to add, edit and delete buildings, including each building's water demand (daily
 * requirement, reserve period, use) and whether a water-sharing arrangement exists. For the
 * selected building, the estimate from its recorded withdrawals is offered as a suggestion; it is
 * only copied into the form when the user asks for it, and only saved when the user saves.
 */
public class BuildingPanel extends RefreshablePanel {

    private final BuildingService service = new BuildingService();
    private final PlanningService planning = new PlanningService();

    private final JTextField nameField = Theme.field(26);
    private final JTextField addressField = Theme.field(26);
    private final JTextField roofField = Theme.field(10);
    private final JComboBox<String> useCombo = Theme.combo(new JComboBox<>(BuildingService.COMMON_USES), 220);
    private final JTextField demandField = Theme.field(10);
    private final JTextField reserveField = Theme.field(String.valueOf(Building.DEFAULT_RESERVE_DAYS), 5);
    private final JCheckBox sharingBox = new JCheckBox("A pipe or tanker arrangement can move water to or from it");
    private final JLabel suggestionLabel = UiUtil.hint(" ");
    private final JButton useSuggestion = Theme.secondaryButton("Use suggestion");
    private double suggestedDemand;

    private final DefaultTableModel model = UiUtil.tableModel("ID", "Name", "Use", "Roof area (m²)",
            "Daily requirement (L)", "Reserve (days)", "Required reserve (L)", "Reserve status", "Sharing");
    private final JTable table = new FitTable(model);
    private List<Building> buildings = new ArrayList<>();

    public BuildingPanel() {
        useCombo.setEditable(true); // any other use may be typed
        useCombo.setSelectedItem("");
        sharingBox.setOpaque(false);
        sharingBox.setFont(Theme.sans(Font.PLAIN, 13));
        sharingBox.setForeground(Theme.CHARCOAL);
        sharingBox.setFocusPainted(false);

        JPanel form = UiUtil.newForm();
        UiUtil.addRow(form, 0, "Building name *", nameField);
        UiUtil.addRow(form, 1, "Address", addressField);
        UiUtil.addRow(form, 2, "Roof area (m²) *", roofField);
        UiUtil.addRow(form, 3, "Building use", useCombo);
        UiUtil.addRow(form, 4, "Daily water requirement (L/day)", demandField);
        UiUtil.addRow(form, 5, "Reserve period (days)", reserveField);
        UiUtil.addRow(form, 6, "Water sharing", sharingBox);

        JButton add = Theme.primaryButton("Add building");
        JButton update = Theme.secondaryButton("Update selected");
        JButton delete = Theme.dangerButton("Delete selected");
        JButton clear = Theme.secondaryButton("Clear form");
        add.addActionListener(e -> onAdd());
        update.addActionListener(e -> onUpdate());
        delete.addActionListener(e -> onDelete());
        clear.addActionListener(e -> clearForm());
        useSuggestion.addActionListener(e -> demandField.setText(plain(suggestedDemand)));
        useSuggestion.setVisible(false);

        JPanel suggestion = new JPanel(new BorderLayout(12, 0));
        suggestion.setOpaque(false);
        suggestion.add(suggestionLabel, BorderLayout.CENTER);
        suggestion.add(useSuggestion, BorderLayout.EAST);
        suggestion.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));

        PaperPanel card = UiUtil.formCard("Add or edit a building",
                UiUtil.leftAligned(form),
                UiUtil.leftAligned(suggestion),
                UiUtil.buttonRow(add, update, delete, clear),
                UiUtil.hint("Leave the daily requirement empty if it is not known yet. Default reserve: 7 days."),
                UiUtil.hint("Deleting a building also removes its installations and all their records."));

        JPanel center = new JPanel(new BorderLayout(0, 18));
        center.setOpaque(false);
        center.add(card, BorderLayout.NORTH);
        center.add(UiUtil.scrollTable(table), BorderLayout.CENTER);
        UiUtil.page(this, new PageHeader("Buildings", "The roofs that catch the rain, and the water each one needs.",
                false), center);

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                fillFormFromSelection();
            }
        });
    }

    @Override
    public void refresh() {
        Map<Integer, PlanningService.BuildingReserve> reserves = new HashMap<>();
        try {
            buildings = service.getAll();
            for (PlanningService.BuildingReserve r : planning.analyseInstitution().buildings()) {
                reserves.put(r.building().id(), r);
            }
        } catch (ServiceException e) {
            UiUtil.error(this, e.getMessage());
            return;
        }
        List<Object[]> rows = new ArrayList<>();
        for (Building b : buildings) {
            PlanningService.BuildingReserve r = reserves.get(b.id());
            rows.add(new Object[]{b.id(), b.name(), b.demandContext(), b.roofAreaSqm(),
                    b.hasDemand() ? (Object) b.dailyDemandLiters() : "Not configured", b.reserveDays(),
                    b.hasDemand() ? (Object) (b.dailyDemandLiters() * b.reserveDays()) : "-",
                    r == null ? "" : r.status().toString(), b.sharingAvailable() ? "Yes" : "No"});
        }
        UiUtil.fill(model, rows);
        UiUtil.fitColumns(table);
        showSuggestion(null);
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
            roofField.setText(plain(b.roofAreaSqm()));
            useCombo.setSelectedItem(b.demandContext());
            demandField.setText(b.hasDemand() ? plain(b.dailyDemandLiters()) : "");
            reserveField.setText(String.valueOf(b.reserveDays()));
            sharingBox.setSelected(b.sharingAvailable());
            showSuggestion(b);
        }
    }

    /** Shows the historical estimate of the selected building (or nothing). */
    private void showSuggestion(Building b) {
        useSuggestion.setVisible(false);
        if (b == null) {
            suggestionLabel.setText("Select a building to see its daily use estimated from records.");
            return;
        }
        try {
            PlanningService.HistoricalDemand h = planning.historicalDemand(b.id());
            if (h.sufficient()) {
                suggestedDemand = h.litersPerDay();
                suggestionLabel.setText("Estimated from records: " + UiUtil.litersCompact(h.litersPerDay())
                        + "/day (" + h.withdrawals() + " withdrawals over " + h.days() + " days).");
                useSuggestion.setVisible(true);
            } else {
                suggestionLabel.setText("Estimate from records: not enough data yet (" + h.withdrawals()
                        + " withdrawals in the observation period).");
            }
        } catch (ServiceException e) {
            suggestionLabel.setText(" ");
        }
    }

    private static String plain(double value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value);
    }

    private void clearForm() {
        table.clearSelection();
        nameField.setText("");
        addressField.setText("");
        roofField.setText("");
        useCombo.setSelectedItem("");
        demandField.setText("");
        reserveField.setText(String.valueOf(Building.DEFAULT_RESERVE_DAYS));
        sharingBox.setSelected(false);
        showSuggestion(null);
    }

    private String use() {
        Object value = useCombo.getEditor().getItem();
        return value == null ? "" : value.toString();
    }

    private void onAdd() {
        try {
            service.add(nameField.getText(), addressField.getText(), roofField.getText(), demandField.getText(),
                    reserveField.getText(), use(), sharingBox.isSelected());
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
            service.update(b.id(), nameField.getText(), addressField.getText(), roofField.getText(),
                    demandField.getText(), reserveField.getText(), use(), sharingBox.isSelected());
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
