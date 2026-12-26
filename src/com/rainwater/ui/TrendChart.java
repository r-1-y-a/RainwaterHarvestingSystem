package com.rainwater.ui;

import javax.swing.JComponent;
import javax.swing.ToolTipManager;
import java.awt.BasicStroke;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.time.Month;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Monthly rainfall and collection. Bars show the water collected each month (forest green: the
 * part that reached the tanks, terracotta: the part that overflowed, stacked); the thin line shows
 * the rainfall in millimetres on the right-hand scale. Hover a month for the exact figures.
 */
final class TrendChart extends JComponent {

    private record Month_(String month, double rainMm, double collected, double overflow, double added) {
    }

    private List<Month_> points = new ArrayList<>();

    TrendChart() {
        setOpaque(false);
        setPreferredSize(new Dimension(520, 310));
        setMinimumSize(new Dimension(360, 250));
        ToolTipManager.sharedInstance().registerComponent(this);
    }

    /** rows have the columns of the monthly report: month, events, rainfall, collected, overflow, added. */
    void setData(List<Object[]> rows) {
        List<Month_> list = new ArrayList<>();
        for (Object[] r : rows) {
            list.add(new Month_(String.valueOf(r[0]), num(r[2]), num(r[3]), num(r[4]), num(r[5])));
        }
        points = list;
        repaint();
    }

    private static double num(Object o) {
        return o instanceof Number n ? n.doubleValue() : 0.0;
    }

    private Rectangle plot() {
        int left = 58;
        int right = 50;
        int top = 44;
        int bottom = 44;
        return new Rectangle(left, top, Math.max(10, getWidth() - left - right), Math.max(10, getHeight() - top - bottom));
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Motifs.aa(g);
        Rectangle plot = plot();

        if (points.isEmpty()) {
            Motifs.ripple(g, getWidth() / 2.0, getHeight() / 2.0 - 10, 70, Theme.alpha(Theme.SAGE, 200), 1.3f);
            g.setFont(Theme.serif(Font.ITALIC, 15));
            g.setColor(Theme.MUTED);
            String text = "No rainfall recorded yet";
            g.drawString(text, (getWidth() - g.getFontMetrics().stringWidth(text)) / 2, getHeight() / 2 + 40);
            g.dispose();
            return;
        }

        double maxLiters = 0;
        double maxMm = 0;
        for (Month_ p : points) {
            maxLiters = Math.max(maxLiters, p.collected());
            maxMm = Math.max(maxMm, p.rainMm());
        }
        double litersTop = niceMax(maxLiters);
        double mmTop = niceMax(maxMm);

        drawLegend(g);

        // grid and both axes
        g.setFont(Theme.sans(Font.PLAIN, 11));
        FontMetrics fm = g.getFontMetrics();
        BasicStroke dashed = new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{3f, 4f}, 0f);
        for (int i = 0; i <= 4; i++) {
            double y = plot.y + plot.height - plot.height * i / 4.0;
            g.setColor(i == 0 ? Theme.SAND_DARK : Theme.SAND);
            g.setStroke(i == 0 ? new BasicStroke(1.2f) : dashed);
            g.draw(new Line2D.Double(plot.x, y, plot.x + plot.width, y));
            g.setColor(Theme.MUTED);
            String left = axis(litersTop * i / 4.0);
            g.drawString(left, plot.x - 8 - fm.stringWidth(left), (float) (y + fm.getAscent() / 2.0 - 1));
            g.drawString(axis(mmTop * i / 4.0), plot.x + plot.width + 8, (float) (y + fm.getAscent() / 2.0 - 1));
        }

        // bars
        double slot = plot.width / (double) points.size();
        double barWidth = Math.min(46, slot * 0.5);
        for (int i = 0; i < points.size(); i++) {
            Month_ p = points.get(i);
            double x = plot.x + slot * i + (slot - barWidth) / 2;
            double addedHeight = p.added() / litersTop * plot.height;
            double overflowHeight = p.overflow() / litersTop * plot.height;
            double base = plot.y + plot.height;
            g.setColor(Theme.FOREST);
            g.fill(new java.awt.geom.Rectangle2D.Double(x, base - addedHeight, barWidth, addedHeight));
            g.setColor(Theme.TERRACOTTA);
            g.fill(new java.awt.geom.Rectangle2D.Double(x, base - addedHeight - overflowHeight, barWidth, overflowHeight));
        }

        // rainfall line
        Path2D line = new Path2D.Double();
        for (int i = 0; i < points.size(); i++) {
            double x = plot.x + slot * i + slot / 2;
            double y = plot.y + plot.height - points.get(i).rainMm() / mmTop * plot.height;
            if (i == 0) {
                line.moveTo(x, y);
            } else {
                line.lineTo(x, y);
            }
        }
        g.setColor(Theme.CHARCOAL);
        g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        if (points.size() > 1) {
            g.draw(line);
        }
        for (int i = 0; i < points.size(); i++) {
            double x = plot.x + slot * i + slot / 2;
            double y = plot.y + plot.height - points.get(i).rainMm() / mmTop * plot.height;
            Ellipse2D dot = new Ellipse2D.Double(x - 4, y - 4, 8, 8);
            g.setColor(Theme.PAPER);
            g.fill(dot);
            g.setColor(Theme.CHARCOAL);
            g.draw(dot);
        }

        // month labels
        for (int i = 0; i < points.size(); i++) {
            YearMonth ym = YearMonth.parse(points.get(i).month());
            String name = ym.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
            double cx = plot.x + slot * i + slot / 2;
            g.setFont(Theme.sans(Font.PLAIN, 12));
            g.setColor(Theme.CHARCOAL);
            g.drawString(name, (float) (cx - g.getFontMetrics().stringWidth(name) / 2.0), plot.y + plot.height + 18);
            if (i == 0 || ym.getMonth() == Month.JANUARY) {
                String year = String.valueOf(ym.getYear());
                g.setFont(Theme.sans(Font.PLAIN, 10));
                g.setColor(Theme.MUTED);
                g.drawString(year, (float) (cx - g.getFontMetrics().stringWidth(year) / 2.0), plot.y + plot.height + 32);
            }
        }
        g.dispose();
    }

    private static final String[] LEGEND_LONG = {"Reached the tanks (L)", "Overflow (L)", "Rainfall (mm, right scale)"};
    private static final String[] LEGEND_SHORT = {"In tanks (L)", "Overflow (L)", "Rain (mm, right)"};

    private void drawLegend(Graphics2D g) {
        g.setFont(Theme.sans(Font.PLAIN, 12));
        FontMetrics fm = g.getFontMetrics();
        int x = plot().x;
        int y = 16;
        // use the shorter wording when the chart is too narrow for the full legend
        String[] text = legendWidth(fm, LEGEND_LONG) <= getWidth() - x ? LEGEND_LONG : LEGEND_SHORT;
        if (legendWidth(fm, text) > getWidth() - x) {
            x = Math.max(0, getWidth() - legendWidth(fm, text));
        }
        g.setColor(Theme.FOREST);
        g.fillRect(x, y - 9, 10, 10);
        g.setColor(Theme.CHARCOAL);
        g.drawString(text[0], x + 15, y);
        x += 15 + fm.stringWidth(text[0]) + 18;
        g.setColor(Theme.TERRACOTTA);
        g.fillRect(x, y - 9, 10, 10);
        g.setColor(Theme.CHARCOAL);
        g.drawString(text[1], x + 15, y);
        x += 15 + fm.stringWidth(text[1]) + 18;
        g.setStroke(new BasicStroke(1.6f));
        g.draw(new Line2D.Double(x, y - 4, x + 14, y - 4));
        g.draw(new Ellipse2D.Double(x + 3, y - 7, 6, 6));
        g.drawString(text[2], x + 20, y);
    }

    private static int legendWidth(FontMetrics fm, String[] text) {
        return 15 + fm.stringWidth(text[0]) + 18 + 15 + fm.stringWidth(text[1]) + 18 + 20 + fm.stringWidth(text[2]);
    }

    /** Rounds up to a "nice" number that divides well by 4 (1, 2, 4, 5, 8 or 10 times a power of ten). */
    private static double niceMax(double value) {
        if (value <= 0) {
            return 4;
        }
        double exp = Math.pow(10, Math.floor(Math.log10(value)));
        double f = value / exp;
        double nice = f <= 1 ? 1 : f <= 2 ? 2 : f <= 4 ? 4 : f <= 5 ? 5 : f <= 8 ? 8 : 10;
        return nice * exp;
    }

    private static String axis(double v) {
        if (v >= 1000) {
            double k = v / 1000.0;
            return (k == Math.rint(k) ? String.format(Locale.US, "%.0fk", k) : String.format(Locale.US, "%.1fk", k));
        }
        return v == Math.rint(v) ? String.format(Locale.US, "%.0f", v) : String.format(Locale.US, "%.1f", v);
    }

    @Override
    public String getToolTipText(MouseEvent e) {
        Rectangle plot = plot();
        if (points.isEmpty() || e.getX() < plot.x || e.getX() > plot.x + plot.width) {
            return null;
        }
        int i = (int) ((e.getX() - plot.x) / (plot.width / (double) points.size()));
        if (i < 0 || i >= points.size()) {
            return null;
        }
        Month_ p = points.get(i);
        YearMonth ym = YearMonth.parse(p.month());
        return String.format(Locale.US,
                "<html><b>%s %d</b><br>Rainfall: %,.1f mm<br>Collected: %,.2f L<br>Reached the tanks: %,.2f L<br>Overflow: %,.2f L</html>",
                ym.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH), ym.getYear(), p.rainMm(),
                p.collected(), p.added(), p.overflow());
    }
}
