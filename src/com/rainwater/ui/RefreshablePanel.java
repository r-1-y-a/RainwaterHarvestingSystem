package com.rainwater.ui;

import javax.swing.JPanel;

/** A screen that can reload its data from the database. MainFrame calls refresh() whenever it is shown. */
public abstract class RefreshablePanel extends JPanel {

    public abstract void refresh();
}
