package com.rainwater.ui;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;

/**
 * The heading of every screen: a serif title, a one-line italic subtitle, and underneath a thin,
 * slightly wobbly hand-drawn line that starts with a small terracotta raindrop. A little sprig
 * grows in the right-hand corner (bigger on the dashboard).
 */
final class PageHeader extends JPanel {

    private final boolean large;
    private final JLabel subtitleLabel;

    PageHeader(String title, String subtitle, boolean large) {
        this.large = large;
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBorder(BorderFactory.createEmptyBorder(0, 0, 22, 0));

        JLabel titleLabel = Theme.label(title, Theme.serif(Font.PLAIN, large ? 32 : 30), Theme.FOREST);
        titleLabel.setAlignmentX(LEFT_ALIGNMENT);
        add(titleLabel);
        add(javax.swing.Box.createVerticalStrut(4));
        subtitleLabel = Theme.label(subtitle, Theme.serif(Font.ITALIC, 15), Theme.MUTED);
        subtitleLabel.setAlignmentX(LEFT_ALIGNMENT);
        add(subtitleLabel);
    }

    /** Changes the italic line under the title (for example to show the institution's name). */
    void setSubtitle(String subtitle) {
        subtitleLabel.setText(subtitle);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0.create();
        Motifs.aa(g);
        int w = getWidth();
        int h = getHeight();

        // botanical sprig and ripples in the corner, kept faint so they never compete with the text
        double sprigHeight = large ? 108 : 68;
        if (large) {
            Motifs.blob(g, w - 100, h - 44, 48, 11, Theme.alpha(Theme.SAND, 90));
        }
        Motifs.ripple(g, w - (large ? 36 : 30), h - 14, large ? 56 : 38, Theme.alpha(Theme.SAGE, 190), 1.2f);
        Motifs.sprig(g, w - (large ? 100 : 62), h - 12, sprigHeight, Theme.alpha(Theme.FOREST, 170),
                Theme.alpha(Theme.SAGE, 215));

        // hand-drawn rule with a raindrop at its start
        g.setColor(Theme.TERRACOTTA);
        g.fill(Motifs.dropShape(8, h - 21, 13));
        Motifs.wobbleLine(g, 22, w, h - 10, 0.9, Theme.SAND_DARK);
        g.dispose();
    }
}
