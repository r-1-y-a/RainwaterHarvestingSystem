package com.rainwater;

import com.rainwater.ui.MainFrame;
import com.rainwater.util.DatabaseInitializer;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.sql.SQLException;

/**
 * Application entry point.
 * 1. Creates the database and tables if needed (existing data is kept).
 * 2. Opens the Swing window.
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
