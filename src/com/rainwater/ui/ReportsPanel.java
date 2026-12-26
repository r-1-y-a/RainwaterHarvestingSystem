package com.rainwater.ui;

import com.rainwater.model.Building;
import com.rainwater.model.ReportTable;
import com.rainwater.service.BuildingService;
import com.rainwater.service.ReportExporter;
import com.rainwater.service.ReportService;
import com.rainwater.service.ServiceException;

import javax.swing.Box;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.io.File;
import java.time.LocalDate;

/** Screen to run the reports, with optional From/To date and building filters, and CSV export. */
public class ReportsPanel extends RefreshablePanel {

    private static final String ALL_BUILDINGS = "All buildings";

    private final ReportService service = new ReportService();
    private final BuildingService buildingService = new BuildingService();

    private final JComboBox<ReportService.Type> typeCombo = Theme.combo(new JComboBox<>(ReportService.Type.values()), 330);
    private final JComboBox<Object> buildingCombo = Theme.combo(new JComboBox<>(), 240);
    private final JTextField fromField = Theme.field(10);
    private final JTextField toField = Theme.field(10);
    private final WrapText summaryText = new WrapText(" ", Theme.serif(Font.ITALIC, 16), Theme.FOREST);
    private final JTable table = new FitTable();
    private ReportTable current;

    public ReportsPanel() {
        JButton run = Theme.primaryButton("Show report");
        JButton clearDates = Theme.secondaryButton("Clear dates");
        JButton export = Theme.secondaryButton("Export CSV...");
        run.addActionListener(e -> runReport());
        clearDates.addActionListener(e -> {
            fromField.setText("");
            toField.setText("");
            runReport();
        });
        export.addActionListener(e -> chooseFileAndExport());
        typeCombo.addActionListener(e -> {
            updateFilters();
            runReport();
        });
        buildingCombo.addActionListener(e -> {
            if (buildingCombo.isEnabled() && buildingCombo.getSelectedItem() != null) {
                runReport();
            }
        });

        // From [....]  to [....] on one line, as a row of the form
        JPanel period = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        period.setOpaque(false);
        period.add(small("From"));
        period.add(Box.createHorizontalStrut(8));
        period.add(fromField);
        period.add(Box.createHorizontalStrut(16));
        period.add(small("to"));
        period.add(Box.createHorizontalStrut(8));
        period.add(toField);

        JPanel form = UiUtil.newForm();
        UiUtil.addRow(form, 0, "Report", typeCombo);
        UiUtil.addRow(form, 1, "Period (yyyy-MM-dd)", period);
        UiUtil.addRow(form, 2, "Building", buildingCombo);

        PaperPanel card = UiUtil.formCard("Choose a report", UiUtil.leftAligned(form),
                UiUtil.buttonRow(run, clearDates, export),
                UiUtil.hint("Both dates are optional: leave them empty to include everything."),
                UiUtil.hint("Tank utilisation and the reserve report always show the current state."));

        JPanel results = new JPanel(new BorderLayout(0, 10));
        results.setOpaque(false);
        summaryText.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 0));
        results.add(summaryText, BorderLayout.NORTH);
        results.add(UiUtil.scrollTable(table), BorderLayout.CENTER);

        JPanel center = new JPanel(new BorderLayout(0, 18));
        center.setOpaque(false);
        center.add(card, BorderLayout.NORTH);
        center.add(results, BorderLayout.CENTER);
        UiUtil.page(this, new PageHeader("Reports", "Collected, stored, used and lost, over any period you choose.",
                false), center);
        updateFilters();
    }

    private static JLabel small(String text) {
        return Theme.label(text, Theme.sans(Font.PLAIN, 13), Theme.CHARCOAL);
    }

    /** Date fields only for reports over a period, the building list only for the reserve report. */
    private void updateFilters() {
        ReportService.Type type = (ReportService.Type) typeCombo.getSelectedItem();
        fromField.setEnabled(type.usesDates());
        toField.setEnabled(type.usesDates());
        buildingCombo.setEnabled(type.usesBuilding());
    }

    @Override
    public void refresh() {
        Object previous = buildingCombo.getSelectedItem();
        buildingCombo.setEnabled(false); // no report runs while the list is rebuilt
        buildingCombo.removeAllItems();
        buildingCombo.addItem(ALL_BUILDINGS);
        try {
            for (Building b : buildingService.getAll()) {
                buildingCombo.addItem(b);
                if (previous instanceof Building p && p.id() == b.id()) {
                    buildingCombo.setSelectedItem(b);
                }
            }
        } catch (ServiceException e) {
            UiUtil.error(this, e.getMessage());
        }
        updateFilters();
        runReport();
    }

    private Integer selectedBuildingId() {
        ReportService.Type type = (ReportService.Type) typeCombo.getSelectedItem();
        return type.usesBuilding() && buildingCombo.getSelectedItem() instanceof Building b ? b.id() : null;
    }

    private void runReport() {
        ReportService.Type type = (ReportService.Type) typeCombo.getSelectedItem();
        try {
            ReportTable result = service.run(type, fromField.getText(), toField.getText(), selectedBuildingId());
            DefaultTableModel model = UiUtil.tableModel(result.columns());
            UiUtil.fill(model, result.rows());
            table.setModel(model);
            UiUtil.fitColumns(table);
            summaryText.setText(result.summary());
            current = result;
        } catch (ServiceException e) {
            UiUtil.error(this, e.getMessage());
        }
    }

    private String title() {
        ReportService.Type type = (ReportService.Type) typeCombo.getSelectedItem();
        String period = type.usesDates() && !(fromField.getText().isBlank() && toField.getText().isBlank())
                ? " (" + fromField.getText().trim() + " to " + toField.getText().trim() + ")" : "";
        return type + period + " - created " + LocalDate.now();
    }

    private void chooseFileAndExport() {
        if (current == null) {
            UiUtil.error(this, "Show a report first.");
            return;
        }
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export report as CSV");
        chooser.setFileFilter(new FileNameExtensionFilter("CSV files (*.csv)", "csv"));
        String name = typeCombo.getSelectedItem().toString().replaceAll("[^A-Za-z0-9]+", "-").toLowerCase();
        chooser.setSelectedFile(new File(name + ".csv"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File file = chooser.getSelectedFile();
        if (!file.getName().toLowerCase().endsWith(".csv")) {
            file = new File(file.getParentFile(), file.getName() + ".csv");
        }
        if (file.exists() && !UiUtil.confirm(this, "Replace the existing file " + file.getName() + "?")) {
            return;
        }
        exportTo(file);
    }

    /** Writes the report shown now to the file (package-private for the UI tests). */
    void exportTo(File file) {
        try {
            ReportExporter.write(title(), current, file.toPath());
            UiUtil.info(this, "Report saved as " + file.getAbsolutePath());
        } catch (ServiceException e) {
            UiUtil.error(this, e.getMessage());
        }
    }
}
