package com.rainwater.ui;

import javax.swing.JLabel;
import java.awt.Color;
import java.awt.Container;
import java.awt.Font;
import java.awt.Insets;

/**
 * A large figure that keeps its full text visible: when the space it is given is too narrow
 * (a small window, or a very large number such as "2,305,400 L"), its font is made smaller, down
 * to 55 % of the normal size; when there is room again, it grows back.
 */
final class FitLabel extends JLabel {

    private final float baseSize;

    FitLabel(String text, Font font, Color color) {
        super(text);
        setFont(font);
        setForeground(color);
        baseSize = font.getSize2D();
    }

    /** The parent asks for the size while laying out: pick the font for the current width first. */
    @Override
    public java.awt.Dimension getPreferredSize() {
        fit();
        return super.getPreferredSize();
    }

    @Override
    public java.awt.Dimension getMaximumSize() {
        return getPreferredSize();
    }

    @Override
    public void setBounds(int x, int y, int width, int height) {
        super.setBounds(x, y, width, height);
        fit();
    }

    @Override
    public void setText(String text) {
        super.setText(text);
        fit();
    }

    /** The width the parent can offer (the label itself may currently be narrower). */
    private int available() {
        Container parent = getParent();
        if (parent == null || parent.getWidth() <= 0) {
            return getWidth();
        }
        Insets in = parent.getInsets();
        return parent.getWidth() - in.left - in.right;
    }

    private void fit() {
        String text = getText();
        Font current = getFont();
        int width = available();
        if (text == null || current == null || width <= 0 || baseSize == 0) {
            return;
        }
        float size = baseSize;
        Font f = current.deriveFont(size);
        while (size > baseSize * 0.55f && getFontMetrics(f).stringWidth(text) + 2 > width) {
            size -= 1f;
            f = current.deriveFont(size);
        }
        if (f.getSize2D() != current.getSize2D()) {
            setFont(f);
        }
    }
}
