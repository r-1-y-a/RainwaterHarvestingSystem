package com.rainwater.ui;

import com.rainwater.model.ReportTable;
import com.rainwater.service.DashboardService;
import com.rainwater.service.PlanningService;
import com.rainwater.service.ReportService;
import com.rainwater.service.ServiceException;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * The welcome screen. Figures are set as typography between thin rules rather than in boxes,
 * followed by a Smart Water Planning overview (reserve counts and totals, and a building-wise
 * comparison of stored water against reserve targets), the state of every tank and the monthly
 * rainfall and collection chart.
 */
public class DashboardPanel extends RefreshablePanel {

    private final DashboardService service = new DashboardService();
    private final ReportService reportService = new ReportService();

    private final JLabel buildings = UiUtil.valueLabel("-", 36);
    private final JLabel installations = UiUtil.valueLabel("-", 36);
    private final JLabel collected = UiUtil.valueLabel("-", 36);
    private final JLabel stored = UiUtil.valueLabel("-", 36);
    private final JLabel consumed = UiUtil.valueLabel("-", 36);
    private final JLabel overflow = UiUtil.valueLabel("-", 36);
    private final JPanel tankList = new JPanel();
    private final TrendChart chart = new TrendChart();

    private final PlanningService planningService = new PlanningService();
    private final PageHeader header = new PageHeader("A little overview of your water harvest", today(), true);
    private final JLabel belowCount = UiUtil.valueLabel("-", 28);
    private final JLabel metCount = UiUtil.valueLabel("-", 28);
    private final JLabel surplusCount = UiUtil.valueLabel("-", 28);
    private final JLabel reserveTotal = UiUtil.valueLabel("-", 28);
    private final JLabel availableTotal = UiUtil.valueLabel("-", 28);
    private final JLabel surplusTotal = UiUtil.valueLabel("-", 28);
    private final JLabel deficitTotal = UiUtil.valueLabel("-", 28);
    private final JLabel demandTotal = UiUtil.valueLabel("-", 28);
    private final ReserveChart reserveChart = new ReserveChart();

    public DashboardPanel() {
        overflow.setForeground(Theme.TERRACOTTA_DARK);

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.add(statsBand());
        body.add(Box.createVerticalStrut(30));
        body.add(planningSection());
        body.add(Box.createVerticalStrut(30));
        body.add(lowerSection());

        UiUtil.page(this, header, body);
    }

    private static String today() {
        return LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH));
    }

    /** Six figures in two rows of three, separated by thin hand-ruled lines. */
    private JComponent statsBand() {
        JPanel band = new JPanel(new GridLayout(2, 3, 0, 0)) {
            @Override
            protected void paintComponent(Graphics g0) {
                super.paintComponent(g0);
                Graphics2D g = (Graphics2D) g0.create();
                Motifs.aa(g);
                int w = getWidth();
                int h = getHeight();
                g.setColor(Theme.SAND_DARK);
                g.drawLine(0, 0, w, 0);
                g.drawLine(0, h - 1, w, h - 1);
                g.setColor(Theme.SAND);
                g.drawLine(0, h / 2, w, h / 2);
                g.drawLine(w / 3, 14, w / 3, h - 14);
                g.drawLine(2 * w / 3, 14, 2 * w / 3, h - 14);
                g.dispose();
            }
        };
        band.setOpaque(false);
        band.add(cell("Registered buildings", buildings));
        band.add(cell("Active installations", installations));
        band.add(cell("Water collected", collected));
        band.add(cell("Currently stored", stored));
        band.add(cell("Water consumed", consumed));
        band.add(cell("Lost to overflow", overflow));
        band.setAlignmentX(Component.LEFT_ALIGNMENT);
        band.setMaximumSize(new Dimension(Integer.MAX_VALUE, 230));
        return band;
    }

    private JComponent cell(String caption, JLabel value) {
        JPanel cell = new JPanel(new BorderLayout());
        cell.setOpaque(false);
        cell.setBorder(BorderFactory.createEmptyBorder(18, 24, 18, 12));
        cell.add(UiUtil.stat(caption, value), BorderLayout.CENTER);
        return cell;
    }

    /** Reserve counts and totals, and the building-wise comparison chart. */
    private JComponent planningSection() {
        belowCount.setForeground(Theme.TERRACOTTA_DARK);
        JPanel section = new JPanel();
        section.setOpaque(false);
        section.setLayout(new BoxLayout(section, BoxLayout.Y_AXIS));
        section.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel title = UiUtil.section("Smart Water Planning");
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel hint = UiUtil.hint("Each building's water against its reserve target. Details on the planning screen.");
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        section.add(title);
        section.add(Box.createVerticalStrut(2));
        section.add(hint);
        section.add(Box.createVerticalStrut(10));
        deficitTotal.setForeground(Theme.TERRACOTTA_DARK);
        section.add(new FigureBand(new String[]{"Below reserve", "Meeting reserve", "With surplus", "Daily demand",
                "Reserve required", "Water available", "Total surplus", "Total deficit"},
                new JLabel[]{belowCount, metCount, surplusCount, demandTotal, reserveTotal, availableTotal,
                        surplusTotal, deficitTotal}, 4));
        section.add(Box.createVerticalStrut(16));
        reserveChart.setAlignmentX(Component.LEFT_ALIGNMENT);
        section.add(reserveChart);
        return section;
    }

    private JComponent lowerSection() {
        tankList.setOpaque(false);
        tankList.setLayout(new BoxLayout(tankList, BoxLayout.Y_AXIS));

        JPanel left = column("Tank monitoring", "Terracotta means a tank is almost full.", tankList);
        JPanel right = column("Rainfall and collection by month", "Hover over a month for the exact figures.", chart);

        JPanel row = new JPanel(new GridBagLayout());
        row.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.gridy = 0;
        g.fill = GridBagConstraints.BOTH;
        g.anchor = GridBagConstraints.NORTHWEST;
        g.weighty = 1;
        g.gridx = 0;
        g.weightx = 0.38;
        g.insets = new Insets(0, 0, 0, 40);
        row.add(left, g);
        g.gridx = 1;
        g.weightx = 0.62;
        g.insets = new Insets(0, 0, 0, 0);
        // the chart keeps its own height at the top, however long the list of tanks becomes
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.NORTHWEST;
        row.add(right, g);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        return row;
    }

    private JPanel column(String heading, String note, JComponent content) {
        JPanel column = new JPanel(new BorderLayout(0, 12));
        column.setOpaque(false);
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        JLabel title = UiUtil.section(heading);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel hint = UiUtil.hint(note);
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        top.add(title);
        top.add(Box.createVerticalStrut(2));
        top.add(hint);
        column.add(top, BorderLayout.NORTH);
        column.add(content, BorderLayout.CENTER);
        return column;
    }

    @Override
    public void refresh() {
        try {
            DashboardService.Summary s = service.getSummary();
            buildings.setText(String.valueOf(s.buildings()));
            installations.setText(String.valueOf(s.activeInstallations()));
            collected.setText(UiUtil.litersCompact(s.collectedLiters()));
            stored.setText(UiUtil.litersCompact(s.storedLiters()));
            consumed.setText(UiUtil.litersCompact(s.consumedLiters()));
            overflow.setText(UiUtil.litersCompact(s.overflowLiters()));

            showTanks(reportService.run(ReportService.Type.TANK_UTILISATION, "", ""));
            chart.setData(reportService.run(ReportService.Type.MONTHLY_COLLECTION, "", "").rows());

            PlanningService.InstitutionPlan plan = planningService.analyseInstitution();
            header.setSubtitle(plan.institution().name() + "  ·  " + today());
            belowCount.setText(String.valueOf(plan.belowReserve()));
            metCount.setText(String.valueOf(plan.reserveMet()));
            surplusCount.setText(String.valueOf(plan.withSurplus()));
            reserveTotal.setText(UiUtil.litersCompact(plan.totalRequiredReserveLiters()));
            availableTotal.setText(UiUtil.litersCompact(plan.totalStoredLiters()));
            demandTotal.setText(UiUtil.litersCompact(plan.totalDailyDemandLiters()));
            surplusTotal.setText(UiUtil.litersCompact(plan.totalSurplusLiters()));
            deficitTotal.setText(UiUtil.litersCompact(plan.totalDeficitLiters()));
            reserveChart.setData(plan.buildings());
        } catch (ServiceException e) {
            UiUtil.error(this, e.getMessage());
        }
    }

    /** One entry per tank: name and status, a water gauge, and the exact figures. */
    private void showTanks(ReportTable tanks) {
        tankList.removeAll();
        if (tanks.rows().isEmpty()) {
            // two short lines, so the hint also fits the narrow column of a small window
            for (String line : new String[]{"No installations yet.", "Add one on the Installations screen."}) {
                JLabel none = UiUtil.hint(line);
                none.setAlignmentX(Component.LEFT_ALIGNMENT);
                tankList.add(none);
            }
        }
        for (Object[] r : tanks.rows()) {
            String name = String.valueOf(r[0]);
            boolean active = "ACTIVE".equals(r[1]);
            double capacity = ((Number) r[2]).doubleValue();
            double storedLiters = ((Number) r[3]).doubleValue();
            double percent = ((Number) r[5]).doubleValue();

            JPanel top = new JPanel(new BorderLayout());
            top.setOpaque(false);
            top.add(Theme.label(name, Theme.sans(Font.BOLD, 13), Theme.CHARCOAL), BorderLayout.WEST);
            top.add(active
                    ? Theme.label("active", Theme.serif(Font.ITALIC, 13), Theme.MUTED)
                    : Theme.label("inactive", Theme.serif(Font.ITALIC, 13), Theme.TERRACOTTA_DARK), BorderLayout.EAST);

            Gauge gauge = new Gauge();
            gauge.setFraction(percent / 100.0);
            JLabel figures = Theme.label(String.format(Locale.US, "%s of %s  ·  %.1f%% full",
                    UiUtil.litersCompact(storedLiters), UiUtil.litersCompact(capacity), percent),
                    Theme.sans(Font.PLAIN, 12), Theme.MUTED);

            JPanel row = new JPanel(new BorderLayout(0, 6));
            row.setOpaque(false);
            row.add(top, BorderLayout.NORTH);
            row.add(gauge, BorderLayout.CENTER);
            row.add(figures, BorderLayout.SOUTH);
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
            tankList.add(row);
            tankList.add(Box.createVerticalStrut(20));
        }
        tankList.revalidate();
        tankList.repaint();
    }
}
