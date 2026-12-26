package com.rainwater.ui;

import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import java.awt.Point;

/** A screen that can reload its data from the database. MainFrame calls open() whenever it is shown. */
public abstract class RefreshablePanel extends JPanel {

    private JScrollPane page;

    public abstract void refresh();

    /** Remembers the scroll pane that holds the whole screen (set by UiUtil.page). */
    void setPage(JScrollPane page) {
        this.page = page;
    }

    /** Called when the screen is opened from the navigation: reloads the data and starts at the top. */
    void open() {
        refresh();
        if (page != null) {
            page.getViewport().setViewPosition(new Point(0, 0));
            SwingUtilities.invokeLater(() -> page.getViewport().setViewPosition(new Point(0, 0)));
        }
    }
}
