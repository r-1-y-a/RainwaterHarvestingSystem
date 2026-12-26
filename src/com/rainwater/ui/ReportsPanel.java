package com.rainwater.ui;

import com.rainwater.model.ReportTable;
import com.rainwater.service.ReportService;
import com.rainwater.service.ServiceException;

import javax.swing.Box;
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
import java.awt.Font;

/** Screen to run the reports, with optional From/To date filters. */
public class ReportsPanel extends RefreshablePanel {

    private final ReportService service = new ReportService();

    private final JComboBox<ReportService.Type> typeCombo = Theme.combo(new JComboBox<>(ReportService.Type.values()), 290);
    private final JTextField fromField = Theme.field(10);
    private final JTextField toField = Theme.field(10);
    private final JLabel summaryLabel = Theme.label(" ", Theme.serif(Font.ITALIC, 16), Theme.FOREST);
    private final JTable table = new JTable();

    public ReportsPanel() {
        JButton run = Theme.primaryButton("Show report");
        JButton clearDates = Theme.secondaryButton("Clear dates");
        run.addActionListener(e -> runReport());
        clearDates.addActionListener(e -> {
            fromField.setText("");
            toField.setText("");
            runReport();
        });
        typeCombo.addActionListener(e -> {
            boolean dates = ((ReportService.Type) typeCombo.getSelectedItem()).usesDates();
            fromField.setEnabled(dates);
            toField.setEnabled(dates);
            runReport();
        });

        // From [....]  to [....] on one line, as the second row of the form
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

        PaperPanel card = UiUtil.formCard("Choose a report", UiUtil.leftAligned(form),
                UiUtil.buttonRow(run, clearDates),
                UiUtil.hint("Both dates are optional: leave them empty to include everything."),
                UiUtil.hint("Tank utilisation always shows the current state."));

        JPanel results = new JPanel(new BorderLayout(0, 10));
        results.setOpaque(false);
        summaryLabel.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 0));
        results.add(summaryLabel, BorderLayout.NORTH);
        results.add(UiUtil.scrollTable(table), BorderLayout.CENTER);

        JPanel center = new JPanel(new BorderLayout(0, 18));
        center.setOpaque(false);
        center.add(card, BorderLayout.NORTH);
        center.add(results, BorderLayout.CENTER);
        UiUtil.page(this, new PageHeader("Reports", "Collected, stored, used and lost, over any period you choose.",
                false), center);
    }

    private static JLabel small(String text) {
        return Theme.label(text, Theme.sans(Font.PLAIN, 13), Theme.CHARCOAL);
    }

    @Override
    public void refresh() {
        runReport();
    }

    private void runReport() {
        ReportService.Type type = (ReportService.Type) typeCombo.getSelectedItem();
        try {
            ReportTable result = service.run(type, fromField.getText(), toField.getText());
            DefaultTableModel model = UiUtil.tableModel(result.columns());
            UiUtil.fill(model, result.rows());
            table.setModel(model);
            UiUtil.fitColumns(table);
            summaryLabel.setText(result.summary());
        } catch (ServiceException e) {
            UiUtil.error(this, e.getMessage());
        }
    }
}
