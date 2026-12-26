package com.rainwater.ui;

import javax.swing.BorderFactory;
import javax.swing.JTextArea;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;

/**
 * Read-only text that wraps onto as many lines as the available width needs (used for
 * recommendations and long summaries, which must never be cut off). It looks like a label.
 */
final class WrapText extends JTextArea {

    WrapText(String text, Font font, Color color) {
        super(text);
        setFont(font);
        setForeground(color);
        setLineWrap(true);
        setWrapStyleWord(true);
        setEditable(false);
        setFocusable(false);
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder());
        setHighlighter(null);
    }

    /** Never ask for more than the parent offers: the text wraps instead. */
    @Override
    public Dimension getMinimumSize() {
        return new Dimension(40, super.getMinimumSize().height);
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
    }

    @Override
    public Dimension getPreferredSize() {
        Dimension d = super.getPreferredSize();
        // before the first layout the width is 0 and the text would be measured as one long line
        return getWidth() == 0 ? new Dimension(Math.min(d.width, 420), d.height) : d;
    }
}
