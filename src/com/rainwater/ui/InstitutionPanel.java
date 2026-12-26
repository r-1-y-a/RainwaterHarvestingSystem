package com.rainwater.ui;

import com.rainwater.model.Institution;
import com.rainwater.service.InstitutionService;
import com.rainwater.service.ServiceException;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.Component;
import java.awt.Font;

/**
 * The institution profile (name, location, contact) and a short description of the
 * application's scope and of the intended responsibilities. One institution per installation.
 */
public class InstitutionPanel extends RefreshablePanel {

    private final InstitutionService service = new InstitutionService();

    private final JTextField nameField = Theme.field(30);
    private final JTextField locationField = Theme.field(30);
    private final JTextField personField = Theme.field(24);
    private final JTextField emailField = Theme.field(24);
    private final JTextField phoneField = Theme.field(16);
    private final JLabel placeholderNote = UiUtil.hint(" ");

    public InstitutionPanel() {
        JPanel form = UiUtil.newForm();
        UiUtil.addRow(form, 0, "Institution name *", nameField);
        UiUtil.addRow(form, 1, "Location / address", locationField);
        UiUtil.addRow(form, 2, "Contact person or office", personField);
        UiUtil.addRow(form, 3, "Contact e-mail", emailField);
        UiUtil.addRow(form, 4, "Contact phone", phoneField);

        JButton save = Theme.primaryButton("Save profile");
        JButton reset = Theme.secondaryButton("Undo changes");
        save.addActionListener(e -> onSave());
        reset.addActionListener(e -> refresh());

        PaperPanel card = UiUtil.formCard("Institution profile", UiUtil.leftAligned(form),
                UiUtil.buttonRow(save, reset), placeholderNote);

        JPanel about = new JPanel();
        about.setOpaque(false);
        about.setLayout(new BoxLayout(about, BoxLayout.Y_AXIS));
        about.add(heading("Scope of this installation"));
        about.add(Box.createVerticalStrut(6));
        about.add(text("One installation of the application serves one institution: its buildings, the "
                + "harvesting installations and tanks of each building, and one central view for the whole "
                + "institution. Another institution can use the software by entering its own profile here and "
                + "registering its own buildings, tanks and water requirements."));
        about.add(Box.createVerticalStrut(18));
        about.add(heading("Intended responsibilities"));
        about.add(Box.createVerticalStrut(6));
        about.add(role("Institution administrator", "keeps this profile up to date, registers buildings and "
                + "installations, sets each building's daily requirement and reserve period, and reviews the "
                + "planning results, reports and recommendations."));
        about.add(role("Building coordinator", "supplies or checks the demand information of a building and "
                + "follows its storage and consumption."));
        about.add(role("Maintenance staff", "records rainfall, withdrawals and tank-related changes."));
        about.add(Box.createVerticalStrut(4));
        about.add(text("These roles describe how the work is meant to be shared. This version is a single-user "
                + "desktop application without logins or permissions, so everyone using this computer can do "
                + "all of the above.", true));

        JPanel center = new JPanel();
        center.setOpaque(false);
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        about.setAlignmentX(Component.LEFT_ALIGNMENT);
        center.add(card);
        center.add(Box.createVerticalStrut(26));
        center.add(about);
        center.add(Box.createVerticalGlue());
        card.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, card.getPreferredSize().height));

        UiUtil.page(this, new PageHeader("Institution", "Who this installation serves, and who does what.", false),
                center);
    }

    private static JComponent heading(String text) {
        JLabel label = UiUtil.section(text);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    private static JComponent text(String text) {
        return text(text, false);
    }

    private static JComponent text(String text, boolean note) {
        WrapText t = new WrapText(text, note ? Theme.serif(Font.ITALIC, 13) : Theme.sans(Font.PLAIN, 13),
                note ? Theme.MUTED : Theme.CHARCOAL);
        t.setAlignmentX(Component.LEFT_ALIGNMENT);
        return t;
    }

    private static JComponent role(String name, String duties) {
        JPanel row = new JPanel();
        row.setOpaque(false);
        row.setLayout(new BoxLayout(row, BoxLayout.Y_AXIS));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel title = Theme.label(name, Theme.sans(Font.BOLD, 13), Theme.FOREST);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.add(title);
        row.add(text(Character.toUpperCase(duties.charAt(0)) + duties.substring(1)));
        row.add(Box.createVerticalStrut(10));
        return row;
    }

    @Override
    public void refresh() {
        try {
            Institution i = service.get();
            nameField.setText(i.name());
            locationField.setText(i.location());
            personField.setText(i.contactPerson());
            emailField.setText(i.contactEmail());
            phoneField.setText(i.contactPhone());
            for (JTextField f : new JTextField[]{nameField, locationField, personField, emailField, phoneField}) {
                f.setCaretPosition(0); // show the start of long texts
            }
            placeholderNote.setText(service.isPlaceholder()
                    ? "Please enter your institution's details: the name is still the placeholder."
                    : "The name appears on the dashboard, the planning screen and the reserve report.");
        } catch (ServiceException e) {
            UiUtil.error(this, e.getMessage());
        }
    }

    private void onSave() {
        try {
            service.update(nameField.getText(), locationField.getText(), personField.getText(), emailField.getText(),
                    phoneField.getText());
            UiUtil.info(this, "Institution profile saved.");
            refresh();
        } catch (ServiceException e) {
            UiUtil.error(this, e.getMessage());
        }
    }
}
