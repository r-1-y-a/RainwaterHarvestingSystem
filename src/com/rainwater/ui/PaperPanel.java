package com.rainwater.ui;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import java.awt.Graphics;
import java.awt.Graphics2D;

/**
 * A sheet of lighter paper with a thin sand border (not a rounded card). Optionally a very faint
 * sprig is drawn in its bottom-right corner.
 */
final class PaperPanel extends JPanel {

    private final boolean decorated;

    PaperPanel(boolean decorated) {
        this.decorated = decorated;
        setOpaque(true);
        setBackground(Theme.PAPER);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.SAND, 1),
                BorderFactory.createEmptyBorder(18, 22, 18, 22)));
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        if (decorated) {
            Graphics2D g = (Graphics2D) g0.create();
            Motifs.aa(g);
            int w = getWidth();
            int h = getHeight();
            Motifs.ripple(g, w - 70, h - 22, 44, Theme.alpha(Theme.SAGE, 120), 1.1f);
            Motifs.sprig(g, w - 120, h - 14, 78, Theme.alpha(Theme.FOREST, 55), Theme.alpha(Theme.SAGE, 85));
            g.dispose();
        }
    }
}
