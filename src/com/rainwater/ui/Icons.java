package com.rainwater.ui;

import javax.swing.Icon;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.QuadCurve2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

/** Simple line icons, drawn with Java2D so that they stay sharp at any size and take any colour. */
final class Icons {

    /** Draws an icon in a square of side s. The colour and stroke are already set. */
    interface Painter {
        void paint(Graphics2D g, double s);
    }

    private Icons() {
    }

    static void draw(Graphics2D g0, Painter painter, double x, double y, int size, Color color) {
        Graphics2D g = (Graphics2D) g0.create();
        Motifs.aa(g);
        g.translate(x, y);
        g.setColor(color);
        g.setStroke(new BasicStroke((float) Math.max(1.5, size / 12.0), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        painter.paint(g, size);
        g.dispose();
    }

    static Icon icon(Painter painter, int size, Color color) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                draw((Graphics2D) g, painter, x, y, size, color);
            }

            @Override
            public int getIconWidth() {
                return size;
            }

            @Override
            public int getIconHeight() {
                return size;
            }
        };
    }

    // ---------- Navigation icons ----------

    /** A young sprout. */
    static final Painter DASHBOARD = (g, s) -> {
        g.draw(new QuadCurve2D.Double(.5 * s, .9 * s, .47 * s, .65 * s, .5 * s, .4 * s));
        g.draw(Motifs.leaf(.49 * s, .66 * s, .36 * s, .11 * s, -0.8));
        g.draw(Motifs.leaf(.49 * s, .52 * s, .32 * s, .1 * s, -Math.PI + 0.8));
        g.draw(Motifs.leaf(.5 * s, .42 * s, .22 * s, .07 * s, -Math.PI / 2));
    };

    /** A house. */
    static final Painter BUILDINGS = (g, s) -> {
        Path2D roof = new Path2D.Double();
        roof.moveTo(.1 * s, .5 * s);
        roof.lineTo(.5 * s, .15 * s);
        roof.lineTo(.9 * s, .5 * s);
        g.draw(roof);
        Path2D body = new Path2D.Double();
        body.moveTo(.22 * s, .44 * s);
        body.lineTo(.22 * s, .86 * s);
        body.lineTo(.78 * s, .86 * s);
        body.lineTo(.78 * s, .44 * s);
        g.draw(body);
        Path2D door = new Path2D.Double();
        door.moveTo(.43 * s, .86 * s);
        door.lineTo(.43 * s, .62 * s);
        door.lineTo(.57 * s, .62 * s);
        door.lineTo(.57 * s, .86 * s);
        g.draw(door);
    };

    /** A water tank. */
    static final Painter INSTALLATIONS = (g, s) -> {
        g.draw(new Ellipse2D.Double(.2 * s, .13 * s, .6 * s, .17 * s));
        g.draw(new Line2D.Double(.2 * s, .22 * s, .2 * s, .78 * s));
        g.draw(new Line2D.Double(.8 * s, .22 * s, .8 * s, .78 * s));
        g.draw(new Arc2D.Double(.2 * s, .7 * s, .6 * s, .17 * s, 180, 180, Arc2D.OPEN));
        Path2D wave = new Path2D.Double();
        wave.moveTo(.3 * s, .55 * s);
        wave.quadTo(.4 * s, .47 * s, .5 * s, .55 * s);
        wave.quadTo(.6 * s, .63 * s, .7 * s, .55 * s);
        g.draw(wave);
    };

    /** A cloud with raindrops. */
    static final Painter RAINFALL = (g, s) -> {
        Area cloud = new Area(new Ellipse2D.Double(.1 * s, .3 * s, .3 * s, .3 * s));
        cloud.add(new Area(new Ellipse2D.Double(.27 * s, .12 * s, .42 * s, .44 * s)));
        cloud.add(new Area(new Ellipse2D.Double(.55 * s, .28 * s, .34 * s, .32 * s)));
        cloud.add(new Area(new Rectangle2D.Double(.25 * s, .42 * s, .5 * s, .18 * s)));
        g.draw(cloud);
        g.draw(new Line2D.Double(.3 * s, .72 * s, .25 * s, .88 * s));
        g.draw(new Line2D.Double(.5 * s, .72 * s, .45 * s, .88 * s));
        g.draw(new Line2D.Double(.7 * s, .72 * s, .65 * s, .88 * s));
    };

    /** A drop with a wave inside. */
    static final Painter STORAGE = (g, s) -> {
        g.draw(Motifs.dropShape(.5 * s, .08 * s, .84 * s));
        Path2D wave = new Path2D.Double();
        wave.moveTo(.33 * s, .62 * s);
        wave.quadTo(.42 * s, .54 * s, .5 * s, .62 * s);
        wave.quadTo(.58 * s, .7 * s, .67 * s, .62 * s);
        g.draw(wave);
    };

    /** A tap with a falling drop. */
    static final Painter WATER_USE = (g, s) -> {
        g.draw(new Line2D.Double(.1 * s, .3 * s, .62 * s, .3 * s));
        g.draw(new Line2D.Double(.62 * s, .3 * s, .62 * s, .44 * s));
        g.draw(new Line2D.Double(.36 * s, .3 * s, .36 * s, .15 * s));
        g.draw(new Line2D.Double(.26 * s, .15 * s, .46 * s, .15 * s));
        g.draw(Motifs.dropShape(.62 * s, .54 * s, .34 * s));
    };

    /** Bars on a baseline. */
    static final Painter REPORTS = (g, s) -> {
        g.draw(new Line2D.Double(.1 * s, .86 * s, .9 * s, .86 * s));
        g.draw(new Rectangle2D.Double(.2 * s, .52 * s, .14 * s, .34 * s));
        g.draw(new Rectangle2D.Double(.43 * s, .32 * s, .14 * s, .54 * s));
        g.draw(new Rectangle2D.Double(.66 * s, .16 * s, .14 * s, .7 * s));
    };

    /** A drop with a level line and a target tick: water measured against a reserve. */
    static final Painter PLANNING = (g, s) -> {
        g.draw(Motifs.dropShape(.42 * s, .08 * s, .84 * s));
        g.draw(new Line2D.Double(.22 * s, .62 * s, .62 * s, .62 * s));
        g.draw(new Line2D.Double(.74 * s, .3 * s, .74 * s, .9 * s));
        g.draw(new Line2D.Double(.68 * s, .45 * s, .92 * s, .45 * s));
    };

    /** A building with columns under a pediment: the institution. */
    static final Painter INSTITUTION = (g, s) -> {
        Path2D roof = new Path2D.Double();
        roof.moveTo(.1 * s, .36 * s);
        roof.lineTo(.5 * s, .12 * s);
        roof.lineTo(.9 * s, .36 * s);
        roof.closePath();
        g.draw(roof);
        for (double x : new double[]{.24, .41, .59, .76}) {
            g.draw(new Line2D.Double(x * s, .44 * s, x * s, .76 * s));
        }
        g.draw(new Line2D.Double(.12 * s, .86 * s, .88 * s, .86 * s));
    };

    // ---------- Dialog icons and application icon ----------

    /** A drop outline with a letter or sign inside (for message dialogs). */
    static Icon notice(Color color, String glyph, int size) {
        return icon((g, s) -> {
            g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(Motifs.dropShape(.5 * s, .04 * s, .92 * s));
            g.setFont(Theme.serif(java.awt.Font.BOLD | java.awt.Font.ITALIC, (float) (s * 0.44)));
            FontMetrics fm = g.getFontMetrics();
            g.drawString(glyph, (float) (s / 2 - fm.stringWidth(glyph) / 2.0), (float) (s * 0.72));
        }, size, color);
    }

    /** The window icon: a parchment drop on forest green, with a terracotta leaf. */
    static BufferedImage appImage() {
        int s = 64;
        BufferedImage image = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        Motifs.aa(g);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setColor(Theme.FOREST);
        g.fill(new Ellipse2D.Double(1, 1, s - 2, s - 2));
        g.setColor(Theme.PARCHMENT);
        g.fill(Motifs.dropShape(31, 11, 42));
        g.setColor(Theme.TERRACOTTA);
        g.fill(Motifs.leaf(33, 47, 20, 6, -0.9));
        g.dispose();
        return image;
    }
}
