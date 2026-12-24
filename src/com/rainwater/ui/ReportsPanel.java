package com.rainwater.ui;

import com.rainwater.model.ReportTable;
import com.rainwater.service.ReportService;
import com.rainwater.service.ServiceException;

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

    private final JComboBox<ReportService.Type> typeCombo = new JComboBox<>(ReportService.Type.values());
    private final JTextField fromField = new JTextField(10);
    private final JTextField toField = new JTextField(10);
    private final JLabel summaryLabel = new JLabel(" ");
    private final JTable table = new JTable();

    public ReportsPanel() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        add(UiUtil.title("Reports"), BorderLayout.NORTH);

        JButton run = new JButton("Show report");
        JButton clearDates = new JButton("Clear dates");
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

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        controls.add(new JLabel("Report:"));
        controls.add(typeCombo);
        controls.add(new JLabel("From:"));
        controls.add(fromField);
        controls.add(new JLabel("To:"));
        controls.add(toField);
        controls.add(run);
        controls.add(clearDates);

        summaryLabel.setFont(summaryLabel.getFont().deriveFont(Font.BOLD, 14f));
        summaryLabel.setForeground(UiUtil.PRIMARY);

        JPanel top = new JPanel(new BorderLayout());
        top.add(controls, BorderLayout.NORTH);
        top.add(UiUtil.hint("Dates are optional (yyyy-MM-dd). Leave empty to include everything. "
                + "Tank utilisation always shows the current state."), BorderLayout.CENTER);
        top.add(summaryLabel, BorderLayout.SOUTH);

        JPanel center = new JPanel(new BorderLayout(0, 10));
        center.add(top, BorderLayout.NORTH);
        center.add(UiUtil.scrollTable(table), BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);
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
            summaryLabel.setText(result.summary());
        } catch (ServiceException e) {
            UiUtil.error(this, e.getMessage());
        }
    }
}
