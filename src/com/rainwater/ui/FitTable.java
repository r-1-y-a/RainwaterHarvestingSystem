package com.rainwater.ui;

import javax.swing.JTable;
import javax.swing.JViewport;
import javax.swing.table.TableColumn;
import javax.swing.table.TableModel;
import java.util.Enumeration;

/**
 * A table that fills the width of its scroll pane while all columns fit, and otherwise keeps
 * each column at the width its contents need and scrolls sideways (for reports with many
 * columns in a small window).
 */
final class FitTable extends JTable {

    FitTable() {
    }

    FitTable(TableModel model) {
        super(model);
    }

    private int preferredTotal() {
        int total = 0;
        for (Enumeration<TableColumn> e = getColumnModel().getColumns(); e.hasMoreElements(); ) {
            total += e.nextElement().getPreferredWidth();
        }
        return total;
    }

    private boolean fits() {
        return !(getParent() instanceof JViewport viewport) || preferredTotal() <= viewport.getWidth();
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return fits();
    }

    @Override
    public void doLayout() {
        if (fits()) {
            if (getAutoResizeMode() != AUTO_RESIZE_SUBSEQUENT_COLUMNS) {
                setAutoResizeMode(AUTO_RESIZE_SUBSEQUENT_COLUMNS);
            }
        } else {
            if (getAutoResizeMode() != AUTO_RESIZE_OFF) {
                setAutoResizeMode(AUTO_RESIZE_OFF);
            }
            for (Enumeration<TableColumn> e = getColumnModel().getColumns(); e.hasMoreElements(); ) {
                TableColumn column = e.nextElement();
                column.setWidth(column.getPreferredWidth());
            }
        }
        super.doLayout();
    }
}
