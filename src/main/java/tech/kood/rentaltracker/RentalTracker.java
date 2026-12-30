package tech.kood.rentaltracker;

import tech.kood.rentaltracker.exception.PersistenceException;
import tech.kood.rentaltracker.infrastructure.DatabaseConnection;
import tech.kood.rentaltracker.infrastructure.AppLogger;

import java.util.Scanner;
import java.util.Map;

public class RentalTracker {
    private final String dbUrl;

    public RentalTracker(String dbUrl) {
        this.dbUrl = dbUrl;
    }

    public void start() {
        Scanner scanner = new Scanner(System.in);
        DatabaseConnection db = new DatabaseConnection(dbUrl);
        try {
            db.connect();
            db.initializeDatabase();
        } catch (PersistenceException e) {
            AppLogger.error("db.open_failed", Map.of("error", errorMessage(e)));
            System.err.println("Could not open the database. Details are in the log.");
            scanner.close();
            return;
        }
        AppLogger.info("db.opened", Map.of("db_url", dbUrl));
        try {
            Menu menu = new Menu(db, scanner);
            menu.authenticateUser();
        } catch (RuntimeException e) {
            AppLogger.error("app.unexpected_error", Map.of("error", errorMessage(e)));
            System.err.println("An error occurred. Details are in the log.");
        } finally {
            scanner.close();
            AppLogger.info("db.closing", Map.of("db_url", dbUrl));
            db.close();
            AppLogger.info("db.closed", Map.of("db_url", dbUrl));
        }
    }

    private static String errorMessage(Exception e) {
        return e.getCause() != null ? e.getCause().getMessage() : e.getMessage();
    }
}
