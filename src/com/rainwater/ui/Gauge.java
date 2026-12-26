package com.rainwater.ui;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/**
 * A horizontal water-level gauge. The water ends in a gently rippling edge. It is forest green,
 * and turns terracotta when the tank is nearly full (95 % or more): more rain would overflow.
 */
final class Gauge extends JComponent {

    private double fraction;

    Gauge() {
        setOpaque(false);
        setPreferredSize(new Dimension(200, 16));
        setMinimumSize(new Dimension(60, 16));
    }

    void setFraction(double value) {
        this.fraction = Math.max(0, Math.min(1, value));
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Motifs.aa(g);
        int w = getWidth() - 1;
        int h = getHeight() - 1;
        RoundRectangle2D track = new RoundRectangle2D.Double(0.5, 0.5, w, h, h, h);
        g.setColor(Theme.SAND_LIGHT);
        g.fill(track);

        double fillWidth = fraction * w;
        if (fillWidth > 1) {
            g.setClip(track);
            Path2D water = new Path2D.Double();
            water.moveTo(0, 0);
            water.lineTo(fillWidth, 0);
            boolean ripple = fillWidth > 6 && fillWidth < w - 2;
            for (int y = 0; y <= h + 1; y++) {
                double edge = fillWidth + (ripple ? Math.sin(y * 0.95) * 1.8 : 0);
                water.lineTo(edge, y);
            }
            water.lineTo(0, h + 1);
            water.closePath();
            Color color = fraction >= 0.95 ? Theme.TERRACOTTA : Theme.FOREST;
            g.setColor(color);
            g.fill(water);
            g.setClip(null);
        }
        g.setColor(Theme.SAND_DARK);
        g.draw(track);
        g.dispose();
    }
}
