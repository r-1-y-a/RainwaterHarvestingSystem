package com.rainwater.ui;

import javax.swing.AbstractButton;
import javax.swing.ButtonModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicButtonUI;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Paints every button in the application. Three kinds, chosen with the client property "kind":
 * "primary" (forest fill), "secondary" (paper with a thin border) and "danger" (terracotta).
 * Buttons without a kind are secondary, except the default button of a dialog, which is primary.
 */
public class ThemedButtonUI extends BasicButtonUI {

    /** Called by Swing (through UIManager "ButtonUI"). */
    public static ComponentUI createUI(JComponent c) {
        return new ThemedButtonUI();
    }

    @Override
    protected void installDefaults(AbstractButton b) {
        super.installDefaults(b);
        b.setOpaque(false);
        b.setRolloverEnabled(true);
        b.setFont(Theme.sans(Font.BOLD, 13));
        b.setBorder(new EmptyBorder(8, 18, 8, 18));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    @Override
    public Dimension getPreferredSize(JComponent c) {
        Dimension d = super.getPreferredSize(c);
        return new Dimension(d.width, Math.max(d.height, 34));
    }

    private static String kindOf(AbstractButton b) {
        Object kind = b.getClientProperty("kind");
        if (kind != null) {
            return kind.toString();
        }
        return b instanceof JButton jb && jb.isDefaultButton() ? "primary" : "secondary";
    }

    @Override
    public void paint(Graphics g0, JComponent c) {
        AbstractButton b = (AbstractButton) c;
        ButtonModel model = b.getModel();
        boolean hover = model.isRollover();
        boolean down = model.isArmed() && model.isPressed();

        Color fill;
        Color line;
        Color text;
        switch (kindOf(b)) {
            case "primary" -> {
                fill = down ? Theme.mix(Theme.FOREST, Theme.CHARCOAL, 0.3f)
                        : hover ? Theme.mix(Theme.FOREST, Theme.SAGE, 0.22f) : Theme.FOREST;
                line = fill;
                text = Theme.PARCHMENT;
            }
            case "danger" -> {
                boolean on = hover || down;
                fill = on ? Theme.TERRACOTTA_DARK : Theme.PAPER;
                line = Theme.TERRACOTTA_DARK;
                text = on ? Theme.PARCHMENT : Theme.TERRACOTTA_DARK;
            }
            default -> {
                fill = down ? Theme.SAND_LIGHT : hover ? Theme.mix(Theme.PAPER, Theme.SAND, 0.35f) : Theme.PAPER;
                line = hover ? Theme.FOREST : Theme.SAND_DARK;
                text = Theme.CHARCOAL;
            }
        }

        Graphics2D g = (Graphics2D) g0.create();
        Motifs.aa(g);
        if (!b.isEnabled()) {
            g.setComposite(java.awt.AlphaComposite.SrcOver.derive(0.45f));
        }
        int w = c.getWidth();
        int h = c.getHeight();
        RoundRectangle2D shape = new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, 9, 9);
        g.setColor(fill);
        g.fill(shape);
        g.setColor(line);
        g.setStroke(new BasicStroke(1f));
        g.draw(shape);

        g.setFont(b.getFont());
        FontMetrics fm = g.getFontMetrics();
        String label = b.getText() == null ? "" : b.getText();
        int x = (w - fm.stringWidth(label)) / 2;
        int y = (h - fm.getHeight()) / 2 + fm.getAscent();
        g.setColor(text);
        g.drawString(label, x, y);

        if (b.hasFocus() && b.isFocusPainted()) {
            g.setColor(Theme.alpha(text, 140));
            g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{2f, 2f}, 0f));
            g.draw(new RoundRectangle2D.Double(3.5, 3.5, w - 7, h - 7, 6, 6));
        }
        g.dispose();
    }
}
