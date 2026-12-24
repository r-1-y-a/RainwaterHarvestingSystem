package com.rainwater.ui;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;
import java.util.Locale;

/** Small helpers shared by all screens, so they look and behave the same. */
final class UiUtil {

    static final Color PRIMARY = new Color(0x0B5C8A);
    static final Color PRIMARY_DARK = new Color(0x083F5F);
    static final Color BACKGROUND = new Color(0xF4F8FB);

    private UiUtil() {
    }

    // ---------- Messages ----------

    static void info(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Done", JOptionPane.INFORMATION_MESSAGE);
    }

    static void error(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Please check", JOptionPane.WARNING_MESSAGE);
    }

    /** Asks a yes/no question; returns true if the user chose Yes. */
    static boolean confirm(Component parent, String message) {
        return JOptionPane.showConfirmDialog(parent, message, "Please confirm", JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    }

    // ---------- Tables ----------

    /** A table model whose cells cannot be edited by typing. */
    static DefaultTableModel tableModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    static JScrollPane scrollTable(JTable table) {
        table.setRowHeight(24);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setFont(table.getTableHeader().getFont().deriveFont(Font.BOLD));
        return new JScrollPane(table);
    }

    /** Replaces all rows of the model. Numbers are shown with 2 decimals and thousands separators. */
    static void fill(DefaultTableModel model, List<Object[]> rows) {
        model.setRowCount(0);
        for (Object[] row : rows) {
            Object[] shown = new Object[row.length];
            for (int i = 0; i < row.length; i++) {
                shown[i] = display(row[i]);
            }
            model.addRow(shown);
        }
    }

    static String display(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof Double d) {
            return String.format(Locale.US, "%,.2f", d);
        }
        return value.toString();
    }

    static String liters(double value) {
        return String.format(Locale.US, "%,.2f L", value);
    }

    // ---------- Layout ----------

    static JLabel title(String text) {
        JLabel label = new JLabel(text);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 22f));
        label.setForeground(PRIMARY_DARK);
        label.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));
        return label;
    }

    /** Adds "label | field" as one row of a form that uses GridBagLayout. */
    static void addRow(JPanel form, int row, String label, JComponent field) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.gridy = row;
        g.anchor = GridBagConstraints.WEST;
        g.insets = new Insets(4, 4, 4, 12);
        form.add(new JLabel(label), g);
        g.gridx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(4, 0, 4, 4);
        form.add(field, g);
    }

    static JPanel newForm() {
        return new JPanel(new GridBagLayout());
    }

    static JLabel hint(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(Color.GRAY);
        return label;
    }
}
