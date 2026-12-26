package com.rainwater.ui;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;

/**
 * Figures set as typography between thin rules (rows of three), as on the dashboard: a small
 * letter-spaced caption above a large serif value.
 */
final class FigureBand extends JPanel {

    private final int rows;
    private final int columns;

    /** Rows of three. captions and values must have the same length, a multiple of 3. */
    FigureBand(String[] captions, JLabel[] values) {
        this(captions, values, 3);
    }

    /** captions and values must have the same length, a multiple of columns. */
    FigureBand(String[] captions, JLabel[] values, int columns) {
        this.columns = columns;
        rows = captions.length / columns;
        setLayout(new GridLayout(rows, columns, 0, 0));
        setOpaque(false);
        for (int i = 0; i < captions.length; i++) {
            JPanel cell = new JPanel(new BorderLayout());
            cell.setOpaque(false);
            cell.setBorder(BorderFactory.createEmptyBorder(18, columns > 3 ? 18 : 24, 18, 8));
            cell.add(UiUtil.stat(captions[i], values[i]), BorderLayout.CENTER);
            add(cell);
        }
        setAlignmentX(Component.LEFT_ALIGNMENT);
        setMaximumSize(new Dimension(Integer.MAX_VALUE, getPreferredSize().height + 20));
    }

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
        for (int r = 1; r < rows; r++) {
            g.drawLine(0, h * r / rows, w, h * r / rows);
        }
        for (int c = 1; c < columns; c++) {
            g.drawLine(w * c / columns, 14, w * c / columns, h - 14);
        }
        g.dispose();
    }
}
