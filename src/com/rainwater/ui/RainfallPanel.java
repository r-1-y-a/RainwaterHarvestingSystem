package com.rainwater.ui;

import com.rainwater.model.Installation;
import com.rainwater.model.RainfallRecord;
import com.rainwater.service.InstallationService;
import com.rainwater.service.RainfallService;
import com.rainwater.service.ServiceException;
import com.rainwater.service.StorageService;
import com.rainwater.service.Validation;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Screen to record rainfall; shows the estimated collection before saving. */
public class RainfallPanel extends RefreshablePanel {

    private final RainfallService service = new RainfallService();
    private final InstallationService installationService = new InstallationService();
    private final StorageService storageService = new StorageService();

    private final JComboBox<Installation> installationCombo = new JComboBox<>();
    private final JTextField dateField = new JTextField(LocalDate.now().toString(), 10);
    private final JTextField rainfallField = new JTextField(10);
    private final JLabel previewLabel = new JLabel();
    private final JLabel infoLabel = UiUtil.hint(" ");
    private final DefaultTableModel model = UiUtil.tableModel("ID", "Date", "Installation", "Rainfall (mm)",
            "Est. collection (L)", "Added to tank (L)", "Overflow (L)");
    private final JTable table = new JTable(model);

    public RainfallPanel() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        add(UiUtil.title("Rainfall & Collection"), BorderLayout.NORTH);

        JPanel form = UiUtil.newForm();
        UiUtil.addRow(form, 0, "Installation (active) *", installationCombo);
        UiUtil.addRow(form, 1, "Date (yyyy-MM-dd) *", dateField);
        UiUtil.addRow(form, 2, "Rainfall (mm) *", rainfallField);

        previewLabel.setFont(previewLabel.getFont().deriveFont(Font.BOLD, 18f));
        previewLabel.setForeground(UiUtil.PRIMARY);
        JButton save = new JButton("Record rainfall");
        save.addActionListener(e -> onRecord());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        buttons.add(save);

        JPanel formWrap = new JPanel(new FlowLayout(FlowLayout.LEFT));
        formWrap.add(form);
        JPanel preview = new JPanel(new BorderLayout());
        preview.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 0));
        preview.add(previewLabel, BorderLayout.NORTH);
        preview.add(infoLabel, BorderLayout.CENTER);
        preview.add(buttons, BorderLayout.SOUTH);

        JPanel top = new JPanel(new BorderLayout());
        top.add(formWrap, BorderLayout.NORTH);
        top.add(preview, BorderLayout.CENTER);

        JPanel center = new JPanel(new BorderLayout(0, 10));
        center.add(top, BorderLayout.NORTH);
        center.add(UiUtil.scrollTable(table), BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);

        // Update the estimate while the user types, or when another installation is chosen.
        rainfallField.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { updatePreview(); }
            public void removeUpdate(DocumentEvent e) { updatePreview(); }
            public void changedUpdate(DocumentEvent e) { updatePreview(); }
        });
        installationCombo.addActionListener(e -> updatePreview());
    }

    @Override
    public void refresh() {
        try {
            Installation previous = (Installation) installationCombo.getSelectedItem();
            installationCombo.removeAllItems();
            for (Installation i : installationService.getAll()) {
                if (i.isActive()) {
                    installationCombo.addItem(i);
                    if (previous != null && previous.id() == i.id()) {
                        installationCombo.setSelectedItem(i);
                    }
                }
            }
            List<Object[]> rows = new ArrayList<>();
            for (RainfallRecord r : service.getAll()) {
                rows.add(new Object[]{r.id(), r.recordDate(), r.installationLabel(), r.rainfallMm(),
                        r.estimatedCollectedLiters(),
                        Validation.round2(r.estimatedCollectedLiters() - r.overflowLiters()), r.overflowLiters()});
            }
            UiUtil.fill(model, rows);
        } catch (ServiceException e) {
            UiUtil.error(this, e.getMessage());
        }
        updatePreview();
    }

    private void updatePreview() {
        Installation inst = (Installation) installationCombo.getSelectedItem();
        if (inst == null) {
            previewLabel.setText("Estimated collection: -");
            infoLabel.setText("No active installation. Add one on the Installations screen.");
            return;
        }
        String info = "Roof " + Validation.format(inst.roofAreaSqm()) + " m² × runoff coefficient "
                + inst.runoffCoefficient() + "  |  Tank capacity " + UiUtil.liters(inst.tankCapacityLiters());
        try {
            StorageService.TankStatus status = storageService.getStatus(inst.id());
            info += "  |  Free space now: " + UiUtil.liters(status.remainingLiters());
        } catch (ServiceException e) {
            // The preview is only a hint; real errors are shown when saving.
        }
        infoLabel.setText(info);
        try {
            double mm = Validation.nonNegative(rainfallField.getText(), "Rainfall", 2000);
            double liters = RainfallService.calculateCollection(mm, inst.roofAreaSqm(), inst.runoffCoefficient());
            previewLabel.setText("Estimated collection: " + UiUtil.liters(liters));
        } catch (ServiceException e) {
            previewLabel.setText("Estimated collection: -");
        }
    }

    private void onRecord() {
        Installation inst = (Installation) installationCombo.getSelectedItem();
        if (inst == null) {
            UiUtil.error(this, "Select an active installation first.");
            return;
        }
        try {
            RainfallService.Result r = service.record(inst.id(), dateField.getText(), rainfallField.getText());
            String message = "Rainfall recorded.\n\nEstimated collection: " + UiUtil.liters(r.collectedLiters())
                    + "\nAdded to tank: " + UiUtil.liters(r.addedToTankLiters())
                    + "\nOverflow (tank full): " + UiUtil.liters(r.overflowLiters())
                    + "\nTank now holds: " + UiUtil.liters(r.newStoredLiters());
            UiUtil.info(this, message);
            rainfallField.setText("");
            refresh();
        } catch (ServiceException e) {
            UiUtil.error(this, e.getMessage());
        }
    }
}
