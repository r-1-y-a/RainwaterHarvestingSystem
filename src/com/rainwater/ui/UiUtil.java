package com.rainwater.ui;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;
import javax.swing.table.TableColumnModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;
import java.util.Locale;

/** Small helpers shared by all screens, so they look and behave the same. */
final class UiUtil {

    private UiUtil() {
    }

    // ---------- Messages (styled through Theme.install) ----------

    static void info(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Done", JOptionPane.INFORMATION_MESSAGE);
    }

    static void error(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Please check", JOptionPane.WARNING_MESSAGE);
    }

    /** Asks a yes/no question; returns true if the user chose Yes. */
    static boolean confirm(Component parent, String message) {
        return JOptionPane.showConfirmDialog(parent, message, "Please confirm", JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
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

    /**
     * Styles the table and wraps it in a scroll pane with a thin sand border. The table keeps room
     * for about five rows; if the window is shorter than that, the whole screen scrolls.
     */
    static JScrollPane scrollTable(JTable table) {
        Theme.styleTable(table);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        // room for five rows, plus a horizontal scroll bar when there are more columns than fit
        table.setPreferredScrollableViewportSize(new Dimension(400, 5 * table.getRowHeight() + 4
                + ThemedScrollBarUI.THICKNESS));
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.SAND, 1));
        scroll.getViewport().setBackground(Theme.PAPER);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        return scroll;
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

    /**
     * Gives each column the width its header and contents need. Extra space is shared out by the
     * table as usual, except that a leading "ID" column stays narrow.
     */
    static void fitColumns(JTable table) {
        TableColumnModel columns = table.getColumnModel();
        int rows = Math.min(table.getRowCount(), 300);
        for (int c = 0; c < columns.getColumnCount(); c++) {
            TableColumn column = columns.getColumn(c);
            TableCellRenderer headerRenderer = column.getHeaderRenderer() != null
                    ? column.getHeaderRenderer() : table.getTableHeader().getDefaultRenderer();
            int width = headerRenderer.getTableCellRendererComponent(table, column.getHeaderValue(),
                    false, false, -1, c).getPreferredSize().width;
            for (int r = 0; r < rows; r++) {
                Component cell = table.prepareRenderer(table.getCellRenderer(r, c), r, c);
                width = Math.max(width, cell.getPreferredSize().width);
            }
            width += 6;
            column.setMinWidth(Math.min(width, 50));
            if (c == 0 && "ID".equals(column.getHeaderValue())) {
                column.setMaxWidth(width);
            } else {
                column.setMaxWidth(Integer.MAX_VALUE);
            }
            column.setPreferredWidth(width);
        }
        table.doLayout();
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

    /** Like liters(), but without decimals when the value is a whole number (for big headline figures). */
    static String litersCompact(double value) {
        if (Math.abs(value - Math.rint(value)) < 0.005) {
            return String.format(Locale.US, "%,.0f L", value);
        }
        return liters(value);
    }

    // ---------- Text and layout ----------

    /** A section heading inside a screen. */
    static JLabel section(String text) {
        return Theme.label(text, Theme.serif(Font.PLAIN, 20), Theme.FOREST);
    }

    /** A short italic note. */
    static JLabel hint(String text) {
        return Theme.label(text, Theme.serif(Font.ITALIC, 13), Theme.MUTED);
    }

    /** A large serif figure; its font shrinks if the space is too narrow for the whole number. */
    static JLabel valueLabel(String text, float size) {
        return new FitLabel(text, Theme.serif(Font.PLAIN, size), Theme.FOREST);
    }

    /** A small caption above a figure: letter-spaced capitals. */
    static JPanel stat(String caption, JLabel value) {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        JLabel captionLabel = Theme.label(caption.toUpperCase(Locale.ROOT), Theme.caps(11), Theme.MUTED);
        captionLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        value.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(captionLabel);
        panel.add(Box.createVerticalStrut(4));
        panel.add(value);
        return panel;
    }

    static JPanel newForm() {
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        return form;
    }

    /** Adds "label | field" as one row of a form. A trailing " *" (required) is shown in terracotta. */
    static void addRow(JPanel form, int row, String label, JComponent field) {
        JLabel text;
        if (label.endsWith(" *")) {
            String color = String.format("#%06X", Theme.TERRACOTTA_DARK.getRGB() & 0xFFFFFF);
            text = new JLabel("<html>" + label.substring(0, label.length() - 2).replace("&", "&amp;")
                    + " <font color='" + color + "'>*</font></html>");
        } else {
            text = new JLabel(label);
        }
        text.setFont(Theme.sans(Font.PLAIN, 13));
        text.setForeground(Theme.CHARCOAL);

        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.gridy = row;
        g.anchor = GridBagConstraints.WEST;
        g.insets = new Insets(5, 0, 5, 18);
        form.add(text, g);
        g.gridx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(5, 0, 5, 0);
        form.add(field, g);
    }

    /** A row of buttons, aligned to the left. */
    static JPanel buttonRow(JButton... buttons) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        row.setOpaque(false);
        for (int i = 0; i < buttons.length; i++) {
            if (i > 0) {
                row.add(Box.createHorizontalStrut(10));
            }
            row.add(buttons[i]);
        }
        return row;
    }

    /** Keeps a component at its natural size, against the left edge. */
    static JPanel leftAligned(JComponent component) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setOpaque(false);
        panel.add(component, BorderLayout.WEST);
        return panel;
    }

    /** A sheet of paper with a serif heading, followed by the given parts, one under the other. */
    static PaperPanel formCard(String heading, JComponent... parts) {
        PaperPanel card = new PaperPanel(true);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        JLabel title = section(heading);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(title);
        card.add(Box.createVerticalStrut(10));
        for (JComponent part : parts) {
            part.setAlignmentX(Component.LEFT_ALIGNMENT);
            card.add(part);
            card.add(Box.createVerticalStrut(12));
        }
        return card;
    }

    /**
     * Builds the standard layout of a screen: the page header above the body, on a parchment
     * background with generous margins, inside a vertical scroll pane that is only needed when the
     * window is too short for the screen.
     */
    static void page(RefreshablePanel screen, JComponent header, JComponent body) {
        screen.setLayout(new BorderLayout(0, 0));
        screen.setOpaque(true);
        screen.setBackground(Theme.PARCHMENT);

        ScrollablePanel content = new ScrollablePanel(new BorderLayout(0, 0));
        content.setOpaque(false);
        content.setBorder(BorderFactory.createEmptyBorder(28, 36, 28, 36));
        content.add(header, BorderLayout.NORTH);
        content.add(body, BorderLayout.CENTER);

        JScrollPane scroll = new JScrollPane(content, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setBackground(Theme.PARCHMENT);
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        screen.add(scroll, BorderLayout.CENTER);
        screen.setPage(scroll);
    }
}
