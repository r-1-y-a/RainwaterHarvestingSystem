package com.rainwater;

import com.rainwater.service.FirstRunService;
import com.rainwater.service.ServiceException;
import com.rainwater.ui.MainFrame;
import com.rainwater.util.DatabaseInitializer;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.sql.SQLException;

/**
 * Application entry point.
 * 1. Creates the database and tables if needed (existing data is kept).
 * 2. On the very first launch with an empty database, loads the demo data.
 * 3. Opens the Swing window.
 */
public class Main {

    public static void main(String[] args) {
        try {
            DatabaseInitializer.initialize();
        } catch (SQLException e) {
            System.err.println("Could not initialise the database: " + e.getMessage());
            JOptionPane.showMessageDialog(null, "Could not initialise the database:\n" + e.getMessage(),
                    "Startup error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        // First launch on an empty database: load the demo data (all-or-nothing, only once).
        // A problem here must not stop the application, so it is only reported.
        try {
            if (DemoDataSeeder.seedOnFirstRun(line -> { }) == FirstRunService.Outcome.SEEDED) {
                System.out.println("First launch: demo data loaded.");
            }
        } catch (ServiceException e) {
            System.err.println("Demo data could not be loaded (nothing was saved; the next start will try again): "
                    + e.getMessage());
        }

        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception e) {
                // Not important: Swing's default look is used instead.
            }
            new MainFrame().setVisible(true);
        });
    }
}
