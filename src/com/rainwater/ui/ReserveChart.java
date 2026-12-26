package com.rainwater.ui;

import com.rainwater.service.PlanningService;
import com.rainwater.service.PlanningService.BuildingReserve;

import javax.swing.JComponent;
import javax.swing.ToolTipManager;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Building-wise comparison of the water stored now against the reserve target, one row per
 * building, on a common litre scale:
 * - the pale track is the active tank capacity;
 * - the filled bar is the stored water: forest green up to the target, sage for the surplus
 *   above it; terracotta when the building is below its target;
 * - a hatched band shows the deficit up to the target;
 * - the dark tick is the reserve target; a dashed terracotta tick beyond the track shows a
 *   wanted reserve that the tanks cannot hold.
 * Hover a row for the exact figures.
 */
final class ReserveChart extends JComponent {

    private static final int ROW = 40;
    private static final int BAR = 14;
    private static final int LEGEND_LINE = 20;

    private List<BuildingReserve> rows = new ArrayList<>();

    ReserveChart() {
        setOpaque(false);
        setMinimumSize(new Dimension(300, 120));
        ToolTipManager.sharedInstance().registerComponent(this);
    }

    void setData(List<BuildingReserve> data) {
        rows = new ArrayList<>(data);
        revalidate();
        repaint();
    }

    // ---------------------------------------------------------------- legend

    private record Item(String text, int kind) {
    }

    private static final Item[] LEGEND = {
            new Item("Stored, target met", 0), new Item("Stored, below target", 1), new Item("Surplus", 2),
            new Item("Deficit", 3), new Item("Reserve target", 4), new Item("Target beyond capacity", 5)};

    private int legendLines(FontMetrics fm, int width) {
        int lines = 1;
        int x = 0;
        for (Item item : LEGEND) {
            int w = 18 + fm.stringWidth(item.text()) + 16;
            if (x > 0 && x + w > width) {
                lines++;
                x = 0;
            }
            x += w;
        }
        return lines;
    }

    private int top() {
        FontMetrics fm = getFontMetrics(Theme.sans(Font.PLAIN, 12));
        return legendLines(fm, Math.max(200, getWidth())) * LEGEND_LINE + 10;
    }

    @Override
    public Dimension getPreferredSize() {
        if (rows.isEmpty()) {
            return new Dimension(420, 34); // just the "no buildings" line
        }
        return new Dimension(420, top() + rows.size() * ROW + 8);
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
    }

    // ---------------------------------------------------------------- geometry

    private int labelWidth() {
        return Math.min(210, Math.max(90, getWidth() / 4));
    }

    private int barLeft() {
        return labelWidth() + 12;
    }

    private int barRight() {
        return getWidth() - 78;
    }

    private double scaleMax() {
        double max = 1;
        for (BuildingReserve r : rows) {
            max = Math.max(max, Math.max(r.capacityLiters(), r.requiredReserveLiters()));
            max = Math.max(max, r.storedLiters());
        }
        return max;
    }

    private double x(double liters) {
        return barLeft() + liters / scaleMax() * (barRight() - barLeft());
    }

    // ---------------------------------------------------------------- painting

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Motifs.aa(g);
        if (rows.isEmpty()) {
            g.setFont(Theme.serif(Font.ITALIC, 14));
            g.setColor(Theme.MUTED);
            g.drawString("No buildings registered yet.", 0, 24);
            g.dispose();
            return;
        }
        drawLegend(g);
        int y = top();
        for (BuildingReserve r : rows) {
            drawRow(g, r, y);
            y += ROW;
        }
        g.dispose();
    }

    private void drawLegend(Graphics2D g) {
        g.setFont(Theme.sans(Font.PLAIN, 12));
        FontMetrics fm = g.getFontMetrics();
        int x = 0;
        int y = 14;
        for (Item item : LEGEND) {
            int w = 18 + fm.stringWidth(item.text()) + 16;
            if (x > 0 && x + w > getWidth()) {
                x = 0;
                y += LEGEND_LINE;
            }
            drawKey(g, item.kind(), x, y - 9);
            g.setColor(Theme.CHARCOAL);
            g.drawString(item.text(), x + 18, y);
            x += w;
        }
    }

    private void drawKey(Graphics2D g, int kind, int x, int y) {
        switch (kind) {
            case 0, 1, 2 -> {
                g.setColor(kind == 0 ? Theme.FOREST : kind == 1 ? Theme.TERRACOTTA : Theme.SAGE);
                g.fillRect(x, y, 11, 11);
            }
            case 3 -> hatch(g, new Rectangle2D.Double(x, y, 11, 11));
            case 4 -> {
                g.setColor(Theme.CHARCOAL);
                g.setStroke(new BasicStroke(2f));
                g.draw(new Line2D.Double(x + 5, y - 1, x + 5, y + 12));
            }
            default -> {
                g.setColor(Theme.TERRACOTTA_DARK);
                g.setStroke(dashed());
                g.draw(new Line2D.Double(x + 5, y - 1, x + 5, y + 12));
            }
        }
        g.setStroke(new BasicStroke(1f));
    }

    private void drawRow(Graphics2D g, BuildingReserve r, int top) {
        int mid = top + ROW / 2;
        double barTop = mid - BAR / 2.0;

        // building name (shortened with "..." if it does not fit)
        g.setFont(Theme.sans(Font.BOLD, 12));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(Theme.CHARCOAL);
        g.drawString(fit(r.building().name(), fm, labelWidth()), 0, mid + fm.getAscent() / 2 - 1);

        double left = barLeft();
        double capacityEnd = x(r.capacityLiters());
        Shape track = new RoundRectangle2D.Double(left, barTop, Math.max(2, capacityEnd - left), BAR, 6, 6);
        g.setColor(Theme.SAND_LIGHT);
        g.fill(track);

        boolean configured = r.status() != PlanningService.Status.NOT_CONFIGURED;
        double stored = r.storedLiters();
        double target = r.effectiveReserveLiters();
        Shape oldClip = g.getClip();
        g.clip(track);
        if (!configured) {
            g.setColor(Theme.alpha(Theme.MUTED, 140));
            g.fill(new Rectangle2D.Double(left, barTop, x(stored) - left, BAR));
        } else {
            boolean below = r.status().belowTarget();
            double metEnd = x(Math.min(stored, target));
            g.setColor(below ? Theme.TERRACOTTA : Theme.FOREST);
            g.fill(new Rectangle2D.Double(left, barTop, metEnd - left, BAR));
            if (stored > target) {
                g.setColor(Theme.SAGE);
                g.fill(new Rectangle2D.Double(metEnd, barTop, x(stored) - metEnd, BAR));
            }
            if (r.deficitLiters() > 0) {
                hatch(g, new Rectangle2D.Double(metEnd, barTop, x(target) - metEnd, BAR));
            }
        }
        g.setClip(oldClip);
        g.setColor(Theme.SAND_DARK);
        g.draw(track);

        if (configured && r.capacityLiters() > 0) {
            g.setColor(Theme.CHARCOAL);
            g.setStroke(new BasicStroke(2f));
            g.draw(new Line2D.Double(x(target), barTop - 5, x(target), barTop + BAR + 5));
        }
        if (configured && r.capacityInsufficient()) {
            g.setColor(Theme.TERRACOTTA_DARK);
            g.setStroke(dashed());
            double xr = x(r.requiredReserveLiters());
            g.draw(new Line2D.Double(xr, barTop - 5, xr, barTop + BAR + 5));
        }
        g.setStroke(new BasicStroke(1f));

        // coverage on the right
        g.setFont(Theme.serif(Font.ITALIC, 13));
        g.setColor(r.status().belowTarget() ? Theme.TERRACOTTA_DARK : Theme.MUTED);
        String right = r.coverageDays() == null ? "not set" : PlanningService.days(r.coverageDays());
        g.drawString(right, barRight() + 10, mid + g.getFontMetrics().getAscent() / 2 - 1);
    }

    private static void hatch(Graphics2D g0, Rectangle2D area) {
        if (area.getWidth() <= 0) {
            return;
        }
        Graphics2D g = (Graphics2D) g0.create();
        g.clip(area);
        g.setColor(Theme.alpha(Theme.TERRACOTTA, 60));
        g.fill(area);
        g.setColor(Theme.TERRACOTTA_DARK);
        g.setStroke(new BasicStroke(1f));
        for (double x = area.getX() - area.getHeight(); x < area.getMaxX(); x += 5) {
            g.draw(new Line2D.Double(x, area.getMaxY(), x + area.getHeight(), area.getY()));
        }
        g.dispose();
    }

    private static BasicStroke dashed() {
        return new BasicStroke(2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{3f, 3f}, 0f);
    }

    private static String fit(String text, FontMetrics fm, int width) {
        if (fm.stringWidth(text) <= width) {
            return text;
        }
        String shortened = text;
        while (shortened.length() > 1 && fm.stringWidth(shortened + "...") > width) {
            shortened = shortened.substring(0, shortened.length() - 1);
        }
        return shortened + "...";
    }

    // ---------------------------------------------------------------- tooltip

    @Override
    public String getToolTipText(MouseEvent e) {
        if (rows.isEmpty()) {
            return null;
        }
        int index = (e.getY() - top()) / ROW;
        if (e.getY() < top() || index < 0 || index >= rows.size()) {
            return null;
        }
        BuildingReserve r = rows.get(index);
        StringBuilder sb = new StringBuilder("<html><b>").append(escape(r.building().name())).append("</b> - ")
                .append(r.status()).append("<br>");
        sb.append("Stored: ").append(UiUtil.liters(r.storedLiters()));
        if (r.status() != PlanningService.Status.NOT_CONFIGURED) {
            sb.append("<br>Reserve target: ").append(UiUtil.liters(r.effectiveReserveLiters()))
                    .append(" (").append(r.inputs().reserveDays()).append(" days of ")
                    .append(UiUtil.liters(r.inputs().dailyDemandLiters())).append(")");
            if (r.capacityInsufficient()) {
                sb.append("<br>Wanted reserve: ").append(UiUtil.liters(r.requiredReserveLiters()))
                        .append(" - more than the tanks hold");
            }
            sb.append(r.surplusLiters() > 0 ? "<br>Surplus: " + UiUtil.liters(r.surplusLiters()) : "")
                    .append(r.deficitLiters() > 0 ? "<br>Deficit: " + UiUtil.liters(r.deficitLiters()) : "");
        }
        sb.append("<br>Active tank capacity: ").append(UiUtil.liters(r.capacityLiters()));
        if (r.utilisationPercent() != null) {
            sb.append(String.format(Locale.US, " (%.1f%% full)", r.utilisationPercent()));
        }
        return sb.append("</html>").toString();
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;");
    }

    /** The colour used for a status in texts. */
    static Color statusColor(PlanningService.Status status) {
        return switch (status) {
            case SURPLUS -> Theme.FOREST;
            case RESERVE_ACHIEVED -> Theme.FOREST;
            case NOT_CONFIGURED -> Theme.MUTED;
            default -> Theme.TERRACOTTA_DARK;
        };
    }
}
