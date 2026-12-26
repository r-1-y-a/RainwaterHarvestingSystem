package com.rainwater.ui;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.plaf.BorderUIResource;
import javax.swing.plaf.FontUIResource;
import javax.swing.plaf.metal.DefaultMetalTheme;
import javax.swing.plaf.metal.MetalLookAndFeel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.font.TextAttribute;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The visual identity of the application: an earthy palette, a serif for headings and a clean
 * sans-serif for everything else. install() applies it to every Swing component, so that
 * dialogs, scroll bars, combo boxes and buttons all match.
 */
public final class Theme {

    // ----- The palette -----
    public static final Color FOREST = new Color(0x344B3B);      // deep forest green
    public static final Color PARCHMENT = new Color(0xE9E6D9);   // warm parchment (backgrounds)
    public static final Color SAGE = new Color(0xA6AE8A);        // sage green
    public static final Color TERRACOTTA = new Color(0xBD765B);  // muted terracotta (accent, warnings)
    public static final Color SAND = new Color(0xD5C6A5);        // sand (borders, separators)
    public static final Color CHARCOAL = new Color(0x393B32);    // charcoal (text)

    // ----- Tints mixed from the palette -----
    public static final Color PAPER = mix(PARCHMENT, Color.WHITE, 0.45f);        // lighter parchment: fields, tables
    public static final Color MUTED = mix(CHARCOAL, PARCHMENT, 0.25f);           // secondary text
    public static final Color FOREST_LIGHT = mix(FOREST, PARCHMENT, 0.12f);      // selected sidebar item
    public static final Color TERRACOTTA_DARK = mix(TERRACOTTA, CHARCOAL, 0.28f);// terracotta used for text
    public static final Color SAND_LIGHT = mix(SAND, PARCHMENT, 0.5f);           // faint lines
    public static final Color SAND_DARK = mix(SAND, CHARCOAL, 0.25f);            // visible borders
    public static final Color ROW_ALT = mix(PAPER, SAND, 0.2f);                  // alternate table rows

    private static final String SERIF = pick("Georgia", "Palatino Linotype", "Cambria", "Serif");
    private static final String SANS = pick("Segoe UI", "Calibri", "Tahoma", "SansSerif");

    private static final Pattern NUMBERISH = Pattern.compile("-?[\\d,]*\\.?\\d+(\\s?L|\\s?%)?");

    private Theme() {
    }

    // ---------- Colours and fonts ----------

    /** Mixes two colours; amount 0 gives a, 1 gives b. */
    public static Color mix(Color a, Color b, float amount) {
        float k = 1f - amount;
        return new Color(Math.round(a.getRed() * k + b.getRed() * amount),
                Math.round(a.getGreen() * k + b.getGreen() * amount),
                Math.round(a.getBlue() * k + b.getBlue() * amount));
    }

    public static Color alpha(Color c, int alpha) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), alpha);
    }

    public static Font serif(int style, float size) {
        return new Font(SERIF, style, 1).deriveFont(size);
    }

    public static Font sans(int style, float size) {
        return new Font(SANS, style, 1).deriveFont(size);
    }

    /** Small, letter-spaced capitals, used for captions. */
    public static Font caps(float size) {
        Map<TextAttribute, Object> attributes = new HashMap<>();
        attributes.put(TextAttribute.TRACKING, 0.08f);
        return sans(Font.BOLD, size).deriveFont(attributes);
    }

    private static String pick(String... names) {
        Set<String> available = Set.of(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
        for (String name : names) {
            if (available.contains(name)) {
                return name;
            }
        }
        return names[names.length - 1];
    }

    // ---------- Installation ----------

    /** Applies the look to the whole application. Call once, on the Swing thread, before any window. */
    public static void install() {
        try {
            MetalLookAndFeel.setCurrentTheme(new DefaultMetalTheme());
            UIManager.setLookAndFeel(new MetalLookAndFeel());
        } catch (Exception e) {
            // The default look is used instead; the colours below still apply to most parts.
        }

        Font body = sans(Font.PLAIN, 13);
        for (String key : new String[]{"Label.font", "Button.font", "TextField.font", "ComboBox.font", "List.font",
                "Table.font", "TextArea.font", "ToolTip.font", "OptionPane.buttonFont", "CheckBox.font"}) {
            UIManager.put(key, new FontUIResource(body));
        }
        UIManager.put("OptionPane.messageFont", new FontUIResource(sans(Font.PLAIN, 14)));
        UIManager.put("TableHeader.font", new FontUIResource(sans(Font.BOLD, 12)));

        UIManager.put("Panel.background", PARCHMENT);
        UIManager.put("Viewport.background", PARCHMENT);
        UIManager.put("OptionPane.background", PARCHMENT);
        UIManager.put("OptionPane.messageForeground", CHARCOAL);
        UIManager.put("OptionPane.border", new BorderUIResource(BorderFactory.createEmptyBorder(18, 20, 14, 20)));
        UIManager.put("OptionPane.buttonAreaBorder", new BorderUIResource(BorderFactory.createEmptyBorder(8, 0, 0, 0)));
        UIManager.put("Label.foreground", CHARCOAL);
        UIManager.put("ScrollPane.border", new BorderUIResource(BorderFactory.createEmptyBorder()));
        UIManager.put("ScrollBar.width", 12);

        UIManager.put("TextField.background", PAPER);
        UIManager.put("TextField.foreground", CHARCOAL);
        UIManager.put("TextField.caretForeground", FOREST);
        UIManager.put("TextField.selectionBackground", SAGE);
        UIManager.put("TextField.selectionForeground", CHARCOAL);
        UIManager.put("TextField.border", new BorderUIResource(fieldBorder(false)));

        UIManager.put("ComboBox.background", PAPER);
        UIManager.put("ComboBox.foreground", CHARCOAL);
        UIManager.put("ComboBox.selectionBackground", SAGE);
        UIManager.put("ComboBox.selectionForeground", CHARCOAL);
        UIManager.put("ComboBox.disabledBackground", mix(PAPER, SAND, 0.25f));
        UIManager.put("ComboBox.disabledForeground", MUTED);
        UIManager.put("TextField.inactiveBackground", mix(PAPER, SAND, 0.25f));
        UIManager.put("TextField.inactiveForeground", MUTED);
        UIManager.put("List.background", PAPER);
        UIManager.put("List.foreground", CHARCOAL);
        UIManager.put("List.selectionBackground", SAGE);
        UIManager.put("List.selectionForeground", CHARCOAL);

        UIManager.put("ToolTip.background", FOREST);
        UIManager.put("ToolTip.foreground", PARCHMENT);
        UIManager.put("ToolTip.border", new BorderUIResource(BorderFactory.createEmptyBorder(6, 9, 6, 9)));

        UIManager.put("ButtonUI", ThemedButtonUI.class.getName());
        UIManager.put("ScrollBarUI", ThemedScrollBarUI.class.getName());
        UIManager.put("ComboBoxUI", ThemedComboBoxUI.class.getName());

        UIManager.put("OptionPane.informationIcon", Icons.notice(FOREST, "i", 44));
        UIManager.put("OptionPane.warningIcon", Icons.notice(TERRACOTTA, "!", 44));
        UIManager.put("OptionPane.errorIcon", Icons.notice(TERRACOTTA, "!", 44));
        UIManager.put("OptionPane.questionIcon", Icons.notice(SAGE, "?", 44));
    }

    // ---------- Component factories ----------

    static Border fieldBorder(boolean focused) {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(focused ? FOREST : SAND_DARK, 1),
                BorderFactory.createEmptyBorder(5, 8, 5, 8));
    }

    /** A text field in the theme (paper background, thin border that darkens on focus). */
    static JTextField field(String text, int columns) {
        JTextField field = new JTextField(text, columns);
        field.setFont(sans(Font.PLAIN, 13));
        field.setBackground(PAPER);
        field.setForeground(CHARCOAL);
        field.setCaretColor(FOREST);
        field.setSelectionColor(SAGE);
        field.setSelectedTextColor(CHARCOAL);
        field.setBorder(fieldBorder(false));
        field.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                field.setBorder(fieldBorder(true));
            }

            @Override
            public void focusLost(FocusEvent e) {
                field.setBorder(fieldBorder(false));
            }
        });
        return field;
    }

    static JTextField field(int columns) {
        return field("", columns);
    }

    /** Gives a combo box a comfortable minimum size that matches the text fields. */
    static <T> JComboBox<T> combo(JComboBox<T> combo, int minWidth) {
        combo.setFont(sans(Font.PLAIN, 13));
        Dimension d = combo.getPreferredSize();
        combo.setPreferredSize(new Dimension(Math.max(d.width, minWidth), 32));
        return combo;
    }

    static JButton primaryButton(String text) {
        return button(text, "primary");
    }

    static JButton secondaryButton(String text) {
        return button(text, "secondary");
    }

    static JButton dangerButton(String text) {
        return button(text, "danger");
    }

    private static JButton button(String text, String kind) {
        JButton button = new JButton(text);
        button.putClientProperty("kind", kind);
        return button;
    }

    static JLabel label(String text, Font font, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(font);
        label.setForeground(color);
        return label;
    }

    // ---------- Tables ----------

    /** Warm, editorial table: thin rules, alternate rows, numbers on the right. */
    static void styleTable(JTable table) {
        table.setRowHeight(30);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(SAND_LIGHT);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setBackground(PAPER);
        table.setForeground(CHARCOAL);
        table.setSelectionBackground(SAGE);
        table.setSelectionForeground(CHARCOAL);
        table.setFont(sans(Font.PLAIN, 13));
        table.setFillsViewportHeight(true);
        table.setFocusable(true);
        table.setDefaultRenderer(Object.class, new CellRenderer());

        JTableHeader header = table.getTableHeader();
        header.setReorderingAllowed(false);
        header.setDefaultRenderer(new HeaderRenderer());
        header.setPreferredSize(new Dimension(header.getPreferredSize().width, 34));
    }

    private static boolean looksNumeric(Object value) {
        return value instanceof Number || (value != null && NUMBERISH.matcher(value.toString().trim()).matches());
    }

    private static final class CellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focus, int row, int column) {
            super.getTableCellRendererComponent(table, value, selected, false, row, column);
            setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
            setHorizontalAlignment(looksNumeric(value) ? RIGHT : LEFT);
            setForeground(CHARCOAL);
            setBackground(selected ? SAGE : (row % 2 == 0 ? PAPER : ROW_ALT));
            // when a cell is too narrow for its text, hovering shows the whole text
            boolean cut = row >= 0 && column >= 0
                    && getPreferredSize().width > table.getColumnModel().getColumn(column).getWidth();
            setToolTipText(cut ? getText() : null);
            return this;
        }
    }

    private static final class HeaderRenderer implements TableCellRenderer {
        private final JLabel label = new JLabel();

        HeaderRenderer() {
            label.setOpaque(true);
            label.setFont(sans(Font.BOLD, 12));
            label.setForeground(FOREST);
            label.setBackground(mix(SAND, PARCHMENT, 0.55f));
            label.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 2, 0, FOREST),
                    BorderFactory.createEmptyBorder(0, 12, 0, 12)));
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focus, int row, int column) {
            label.setText(value == null ? "" : value.toString());
            boolean numeric = table.getRowCount() > 0 && looksNumeric(table.getValueAt(0, column));
            label.setHorizontalAlignment(numeric ? JLabel.RIGHT : JLabel.LEFT);
            return label;
        }
    }
}
