package com.rainwater.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.CubicCurve2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.Random;

/**
 * Small hand-drawn style shapes (raindrops, ripples, sprigs, wobbly lines, organic blobs) painted
 * with Java2D. No image files are needed. Shapes use fixed random seeds, so they look the same
 * every time they are painted.
 */
final class Motifs {

    private Motifs() {
    }

    static void aa(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }

    /** A teardrop whose tip is at (cx, top) and which is h tall. */
    static Path2D dropShape(double cx, double top, double h) {
        double r = h * 0.31;
        double cy = top + h - r;
        Path2D p = new Path2D.Double();
        p.moveTo(cx, top);
        p.curveTo(cx + r * 0.15, top + h * 0.28, cx + r, cy - r * 0.55, cx + r, cy);
        p.curveTo(cx + r, cy + r * 0.56, cx + r * 0.55, cy + r, cx, cy + r);
        p.curveTo(cx - r * 0.55, cy + r, cx - r, cy + r * 0.56, cx - r, cy);
        p.curveTo(cx - r, cy - r * 0.55, cx - r * 0.15, top + h * 0.28, cx, top);
        p.closePath();
        return p;
    }

    /** A pointed leaf starting at (x, y), pointing in direction angle (radians), len long. */
    static Path2D leaf(double x, double y, double len, double halfWidth, double angle) {
        Path2D p = new Path2D.Double();
        p.moveTo(0, 0);
        p.curveTo(len * 0.25, -halfWidth * 1.25, len * 0.75, -halfWidth * 0.8, len, 0);
        p.curveTo(len * 0.75, halfWidth * 0.8, len * 0.25, halfWidth * 1.25, 0, 0);
        p.closePath();
        AffineTransform t = AffineTransform.getTranslateInstance(x, y);
        t.rotate(angle);
        p.transform(t);
        return p;
    }

    /** A small botanical sprig growing up from (x, y): a curved stem with paired leaves. */
    static void sprig(Graphics2D g0, double x, double y, double h, Color stem, Color leafColor) {
        Graphics2D g = (Graphics2D) g0.create();
        aa(g);
        CubicCurve2D.Double c = new CubicCurve2D.Double(x, y, x - h * 0.12, y - h * 0.35,
                x + h * 0.15, y - h * 0.65, x + h * 0.05, y - h);
        g.setColor(stem);
        g.setStroke(new BasicStroke((float) Math.max(1.2, h / 55), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(c);
        double[] ts = {0.28, 0.46, 0.64, 0.82};
        for (int i = 0; i < ts.length; i++) {
            Point2D p = bezier(c, ts[i]);
            double len = h * (0.30 - i * 0.04);
            double hw = len * 0.3;
            double spread = 0.85 - i * 0.07;
            g.setColor(leafColor);
            g.fill(leaf(p.getX(), p.getY(), len, hw, -spread));
            g.fill(leaf(p.getX(), p.getY(), len * 0.92, hw, -Math.PI + spread));
        }
        Point2D tip = bezier(c, 1.0);
        g.fill(leaf(tip.getX(), tip.getY(), h * 0.2, h * 0.055, -Math.PI / 2 - 0.1));
        g.dispose();
    }

    private static Point2D bezier(CubicCurve2D c, double t) {
        double u = 1 - t;
        double x = u * u * u * c.getX1() + 3 * u * u * t * c.getCtrlX1() + 3 * u * t * t * c.getCtrlX2() + t * t * t * c.getX2();
        double y = u * u * u * c.getY1() + 3 * u * u * t * c.getCtrlY1() + 3 * u * t * t * c.getCtrlY2() + t * t * t * c.getY2();
        return new Point2D.Double(x, y);
    }

    /** Hand-drawn water ripples: three broken, slightly uneven ellipses around (cx, cy). */
    static void ripple(Graphics2D g0, double cx, double cy, double maxRadius, Color color, float width) {
        Graphics2D g = (Graphics2D) g0.create();
        aa(g);
        g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 1; i <= 3; i++) {
            double rx = maxRadius * i / 3.0;
            double ry = rx * 0.36;
            g.setColor(Theme.alpha(color, Math.max(30, color.getAlpha() - (i - 1) * 55)));
            g.draw(new Arc2D.Double(cx - rx, cy - ry, rx * 2, ry * 2, 20 + i * 37, 290 + i * 12, Arc2D.OPEN));
        }
        g.dispose();
    }

    /** A thin, gently wobbling line, like one drawn by hand with a fine pen. */
    static void wobbleLine(Graphics2D g0, double x1, double x2, double y, double amplitude, Color color) {
        Graphics2D g = (Graphics2D) g0.create();
        aa(g);
        Random random = new Random(7);
        Path2D p = new Path2D.Double();
        double step = 16;
        double px = x1;
        double py = y;
        p.moveTo(px, py);
        for (double x = x1 + step; x < x2 + step; x += step) {
            double nx = Math.min(x, x2);
            double ny = y + (random.nextDouble() * 2 - 1) * amplitude;
            p.quadTo((px + nx) / 2, (py + ny) / 2 + (random.nextDouble() * 2 - 1) * amplitude, nx, ny);
            px = nx;
            py = ny;
        }
        g.setColor(color);
        g.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(p);
        g.dispose();
    }

    /** A soft organic blob (like a pebble or a puddle), used very sparingly as a background shape. */
    static void blob(Graphics2D g0, double cx, double cy, double radius, long seed, Color color) {
        Graphics2D g = (Graphics2D) g0.create();
        aa(g);
        Random random = new Random(seed);
        int n = 7;
        double[] px = new double[n];
        double[] py = new double[n];
        for (int i = 0; i < n; i++) {
            double angle = 2 * Math.PI * i / n;
            double r = radius * (0.72 + random.nextDouble() * 0.42);
            px[i] = cx + Math.cos(angle) * r;
            py[i] = cy + Math.sin(angle) * r * 0.82;
        }
        Path2D p = new Path2D.Double();
        p.moveTo((px[n - 1] + px[0]) / 2, (py[n - 1] + py[0]) / 2);
        for (int i = 0; i < n; i++) {
            int next = (i + 1) % n;
            p.quadTo(px[i], py[i], (px[i] + px[next]) / 2, (py[i] + py[next]) / 2);
        }
        p.closePath();
        g.setColor(color);
        g.fill(p);
        g.dispose();
    }
}
