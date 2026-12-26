package com.rainwater.ui;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.ListCellRenderer;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicComboBoxRenderer;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicComboPopup;
import javax.swing.plaf.basic.ComboPopup;
import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;

/** Combo boxes in the theme: paper background, thin border and a small chevron. */
public class ThemedComboBoxUI extends BasicComboBoxUI {

    /** Called by Swing (through UIManager "ComboBoxUI"). */
    public static ComponentUI createUI(JComponent c) {
        return new ThemedComboBoxUI();
    }

    @Override
    public void installUI(JComponent c) {
        super.installUI(c);
        JComboBox<?> box = (JComboBox<?>) c;
        box.setBorder(BorderFactory.createLineBorder(Theme.SAND_DARK, 1));
        box.setBackground(Theme.PAPER);
        box.setForeground(Theme.CHARCOAL);
        box.setFont(Theme.sans(Font.PLAIN, 13));
    }

    @Override
    protected JButton createArrowButton() {
        return new Chevron();
    }

    @Override
    protected ComboPopup createPopup() {
        BasicComboPopup popup = new BasicComboPopup(comboBox);
        popup.setBorder(BorderFactory.createLineBorder(Theme.SAND_DARK, 1));
        return popup;
    }

    @Override
    protected ListCellRenderer<Object> createRenderer() {
        return new BasicComboBoxRenderer.UIResource() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean selected, boolean focus) {
                super.getListCellRendererComponent(list, value, index, selected, focus);
                setBorder(new EmptyBorder(5, 8, 5, 8));
                setFont(Theme.sans(Font.PLAIN, 13));
                setBackground(selected ? Theme.SAGE : Theme.PAPER);
                setForeground(Theme.CHARCOAL);
                return this;
            }
        };
    }

    /** The little arrow at the right edge. */
    private static final class Chevron extends JButton {
        Chevron() {
            setBorder(BorderFactory.createEmptyBorder());
            setFocusable(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setPreferredSize(new Dimension(28, 20));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Motifs.aa(g);
            g.setColor(Theme.PAPER);
            g.fillRect(0, 0, getWidth(), getHeight());
            double cx = getWidth() / 2.0;
            double cy = getHeight() / 2.0;
            Path2D chevron = new Path2D.Double();
            chevron.moveTo(cx - 4, cy - 2);
            chevron.lineTo(cx, cy + 2);
            chevron.lineTo(cx + 4, cy - 2);
            g.setColor(Theme.FOREST);
            g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(chevron);
            g.dispose();
        }
    }
}
