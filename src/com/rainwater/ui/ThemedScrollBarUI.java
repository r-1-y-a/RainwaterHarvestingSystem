package com.rainwater.ui;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JScrollBar;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.RoundRectangle2D;

/** A slim scroll bar: no arrow buttons, a faint track and a sage thumb. */
public class ThemedScrollBarUI extends BasicScrollBarUI {

    /** Width of a vertical (height of a horizontal) scroll bar. */
    static final int THICKNESS = 12;

    /** Called by Swing (through UIManager "ScrollBarUI"). */
    public static ComponentUI createUI(JComponent c) {
        return new ThemedScrollBarUI();
    }

    @Override
    protected JButton createDecreaseButton(int orientation) {
        return invisibleButton();
    }

    @Override
    protected JButton createIncreaseButton(int orientation) {
        return invisibleButton();
    }

    private JButton invisibleButton() {
        JButton button = new JButton();
        Dimension zero = new Dimension(0, 0);
        button.setPreferredSize(zero);
        button.setMinimumSize(zero);
        button.setMaximumSize(zero);
        return button;
    }

    @Override
    public Dimension getPreferredSize(JComponent c) {
        return ((JScrollBar) c).getOrientation() == JScrollBar.VERTICAL ? new Dimension(THICKNESS, 48) : new Dimension(48, THICKNESS);
    }

    @Override
    protected void paintTrack(Graphics g0, JComponent c, Rectangle bounds) {
        Graphics2D g = (Graphics2D) g0.create();
        Motifs.aa(g);
        g.setColor(Theme.alpha(Theme.SAND, 70));
        g.fill(new RoundRectangle2D.Double(bounds.x + 3, bounds.y + 2, bounds.width - 6, bounds.height - 4, 6, 6));
        g.dispose();
    }

    @Override
    protected void paintThumb(Graphics g0, JComponent c, Rectangle bounds) {
        if (bounds.isEmpty() || !scrollbar.isEnabled()) {
            return;
        }
        Graphics2D g = (Graphics2D) g0.create();
        Motifs.aa(g);
        g.setColor(isDragging || isThumbRollover() ? Theme.mix(Theme.SAGE, Theme.FOREST, 0.35f) : Theme.SAGE);
        g.fill(new RoundRectangle2D.Double(bounds.x + 2, bounds.y + 2, bounds.width - 4, bounds.height - 4, 8, 8));
        g.dispose();
    }
}
