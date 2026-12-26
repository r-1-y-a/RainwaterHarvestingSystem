package com.rainwater.ui;

import com.rainwater.service.PlanningService;
import com.rainwater.service.PlanningService.BuildingReserve;
import com.rainwater.service.PlanningService.HistoricalDemand;
import com.rainwater.service.PlanningService.InstitutionPlan;
import com.rainwater.service.PlanningService.SharingOpportunity;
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
import java.util.Locale;

/**
 * Smart Water Planning: the institution-wide reserve picture, a building-wise comparison of
 * stored water against each reserve target, the analysis and recommendations for every
 * building, and potential water-sharing opportunities (suggestions only; nothing is moved).
 */
public class PlanningPanel extends RefreshablePanel {

    private final PlanningService service = new PlanningService();

    private final PageHeader header = new PageHeader("Smart Water Planning",
            "Demand-aware reserves, surpluses and shortfalls, building by building.", false);
    private final JLabel demand = UiUtil.valueLabel("-", 30);
    private final JLabel required = UiUtil.valueLabel("-", 30);
    private final JLabel available = UiUtil.valueLabel("-", 30);
    private final JLabel surplus = UiUtil.valueLabel("-", 30);
    private final JLabel deficit = UiUtil.valueLabel("-", 30);
    private final JLabel counts = UiUtil.valueLabel("-", 30);
    private final ReserveChart chart = new ReserveChart();
    private final JPanel buildingList = column();
    private final JPanel sharingList = column();

    public PlanningPanel() {
        deficit.setForeground(Theme.TERRACOTTA_DARK);

        JPanel body = column();
        body.add(new FigureBand(new String[]{"Daily demand", "Reserve required", "Water available now",
                "Surplus above targets", "Deficit below targets", "Below · met · surplus"},
                new JLabel[]{demand, required, available, surplus, deficit, counts}));
        body.add(Box.createVerticalStrut(28));
        body.add(section("Reserve comparison", "Stored water against each building's reserve target, on one "
                + "scale. Hover a row for the figures.", chart));
        body.add(Box.createVerticalStrut(28));
        body.add(section("Building by building", "Status, reserve, figures and the recommended action. "
                + "Requirements are entered on the Buildings screen.", buildingList));
        body.add(Box.createVerticalStrut(28));
        body.add(section("Water-sharing opportunities", "Suggestions only: the application never moves water "
                + "between buildings. Any transfer needs human approval and suitable infrastructure.", sharingList));

        UiUtil.page(this, header, body);
    }

    private static JPanel column() {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        return panel;
    }

    private static JComponent section(String title, String note, JComponent content) {
        JPanel section = column();
        JLabel heading = UiUtil.section(title);
        heading.setAlignmentX(Component.LEFT_ALIGNMENT);
        section.add(heading);
        section.add(Box.createVerticalStrut(2));
        section.add(wrap(note, Theme.serif(Font.ITALIC, 13), Theme.MUTED));
        section.add(Box.createVerticalStrut(12));
        content.setAlignmentX(Component.LEFT_ALIGNMENT);
        section.add(content);
        return section;
    }

    private static WrapText wrap(String text, Font font, java.awt.Color color) {
        WrapText t = new WrapText(text, font, color);
        t.setAlignmentX(Component.LEFT_ALIGNMENT);
        return t;
    }

    @Override
    public void refresh() {
        InstitutionPlan plan;
        try {
            plan = service.analyseInstitution();
        } catch (ServiceException e) {
            UiUtil.error(this, e.getMessage());
            return;
        }
        header.setSubtitle(plan.institution().name() + "  ·  reserves, surpluses and shortfalls.");
        demand.setText(UiUtil.litersCompact(plan.totalDailyDemandLiters()) + "/day");
        required.setText(UiUtil.litersCompact(plan.totalRequiredReserveLiters()));
        available.setText(UiUtil.litersCompact(plan.totalStoredLiters()));
        surplus.setText(UiUtil.litersCompact(plan.totalSurplusLiters()));
        deficit.setText(UiUtil.litersCompact(plan.totalDeficitLiters()));
        counts.setText(plan.belowReserve() + " · " + plan.reserveMet() + " · " + plan.withSurplus());
        chart.setData(plan.buildings());

        buildingList.removeAll();
        if (plan.buildings().isEmpty()) {
            buildingList.add(wrap("No buildings yet. Add buildings and their daily water requirement on the "
                    + "Buildings screen.", Theme.serif(Font.ITALIC, 13), Theme.MUTED));
        }
        for (BuildingReserve r : plan.buildings()) {
            buildingList.add(entry(r));
        }

        sharingList.removeAll();
        for (SharingOpportunity o : plan.opportunities()) {
            sharingList.add(opportunity(o));
            sharingList.add(Box.createVerticalStrut(10));
        }
        for (String note : plan.notes()) {
            sharingList.add(wrap(note, Theme.serif(Font.ITALIC, 13), Theme.MUTED));
            sharingList.add(Box.createVerticalStrut(6));
        }
        if (plan.opportunities().isEmpty() && plan.notes().isEmpty()) {
            sharingList.add(wrap("No water-sharing opportunity at present.", Theme.serif(Font.ITALIC, 13),
                    Theme.MUTED));
        }
        revalidate();
        repaint();
    }

    /** One building: name, use and status; figures; demand source; recommended actions. */
    private JComponent entry(BuildingReserve r) {
        JPanel entry = column();
        entry.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.SAND),
                BorderFactory.createEmptyBorder(12, 0, 14, 0)));

        JPanel top = new JPanel(new BorderLayout(12, 0));
        top.setOpaque(false);
        top.setAlignmentX(Component.LEFT_ALIGNMENT);
        JPanel name = new JPanel();
        name.setOpaque(false);
        name.setLayout(new BoxLayout(name, BoxLayout.X_AXIS));
        name.add(Theme.label(r.building().name(), Theme.sans(Font.BOLD, 14), Theme.CHARCOAL));
        if (!r.building().demandContext().isBlank()) {
            name.add(Box.createHorizontalStrut(10));
            name.add(Theme.label(r.building().demandContext().toLowerCase(Locale.ROOT),
                    Theme.serif(Font.ITALIC, 13), Theme.MUTED));
        }
        top.add(name, BorderLayout.WEST);
        String status = r.status().toString().toUpperCase(Locale.ROOT)
                + (r.capacityInsufficient() && r.status() != PlanningService.Status.NO_ACTIVE_STORAGE
                ? "  ·  CAPACITY SHORT" : "");
        top.add(Theme.label(status, Theme.caps(11), ReserveChart.statusColor(r.status())), BorderLayout.EAST);
        top.setMaximumSize(new Dimension(Integer.MAX_VALUE, top.getPreferredSize().height));
        entry.add(top);
        entry.add(Box.createVerticalStrut(6));

        entry.add(wrap(figures(r), Theme.sans(Font.PLAIN, 12), Theme.CHARCOAL));
        entry.add(Box.createVerticalStrut(3));
        entry.add(wrap(demandLine(r), Theme.sans(Font.PLAIN, 12), Theme.MUTED));
        entry.add(Box.createVerticalStrut(8));

        JPanel actions = column();
        actions.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 3, 0, 0, r.status().belowTarget() ? Theme.TERRACOTTA : Theme.SAGE),
                BorderFactory.createEmptyBorder(0, 12, 0, 0)));
        for (int i = 0; i < r.recommendations().size(); i++) {
            if (i > 0) {
                actions.add(Box.createVerticalStrut(4));
            }
            actions.add(wrap(r.recommendations().get(i), Theme.serif(i == 0 ? Font.PLAIN : Font.ITALIC, 14),
                    i == 0 ? Theme.FOREST : Theme.CHARCOAL));
        }
        entry.add(actions);
        return entry;
    }

    private static String figures(BuildingReserve r) {
        StringBuilder sb = new StringBuilder();
        if (r.status() != PlanningService.Status.NOT_CONFIGURED) {
            sb.append("Reserve target ").append(UiUtil.litersCompact(r.effectiveReserveLiters()));
            if (r.capacityInsufficient()) {
                sb.append(" (wanted ").append(UiUtil.litersCompact(r.requiredReserveLiters())).append(")");
            }
            sb.append("  ·  ");
        }
        sb.append("Stored ").append(UiUtil.litersCompact(r.storedLiters()));
        if (r.coverageDays() != null) {
            sb.append("  ·  Covers ").append(PlanningService.days(r.coverageDays()));
        }
        if (r.surplusLiters() > 0) {
            sb.append("  ·  Surplus ").append(UiUtil.litersCompact(r.surplusLiters()));
        }
        if (r.deficitLiters() > 0) {
            sb.append("  ·  Deficit ").append(UiUtil.litersCompact(r.deficitLiters()));
        }
        sb.append("  ·  ").append(r.inputs().activeTanks()).append(r.inputs().activeTanks() == 1 ? " tank, " : " tanks, ")
                .append(UiUtil.litersCompact(r.capacityLiters()));
        if (r.utilisationPercent() != null) {
            sb.append(String.format(Locale.US, " (%.1f%% full)", r.utilisationPercent()));
        }
        return sb.toString();
    }

    private static String demandLine(BuildingReserve r) {
        String configured = r.inputs().dailyDemandLiters() > 0
                ? "Daily requirement " + UiUtil.litersCompact(r.inputs().dailyDemandLiters()) + "/day (manual) for "
                  + r.inputs().reserveDays() + " days of reserve"
                : "Daily requirement not configured";
        HistoricalDemand h = r.inputs().history();
        String history = h == null ? "" : h.sufficient()
                ? "  ·  Recorded use " + UiUtil.litersCompact(h.litersPerDay()) + "/day (estimated from "
                  + h.withdrawals() + " withdrawals over " + h.days() + " days)"
                : "  ·  Recorded use: not enough data for an estimate";
        return configured + history;
    }

    private static JComponent opportunity(SharingOpportunity o) {
        JPanel box = column();
        box.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 3, 0, 0, Theme.FOREST),
                BorderFactory.createEmptyBorder(2, 12, 2, 0)));
        JLabel title = Theme.label("POTENTIAL OPPORTUNITY  ·  NEEDS HUMAN APPROVAL", Theme.caps(11), Theme.FOREST);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        box.add(title);
        box.add(Box.createVerticalStrut(4));
        box.add(wrap(o.message(), Theme.serif(Font.PLAIN, 14), Theme.CHARCOAL));
        return box;
    }
}
