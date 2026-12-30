package tech.kood.rentaltracker;

import tech.kood.rentaltracker.infrastructure.AppLogger;
import java.nio.file.Path;
import java.util.Objects;

public class Main {
    public static void main(String[] args) {
        String dbPath = Objects.requireNonNullElse(System.getenv("DB_PATH"), "app.db");

        String logPath = Objects.requireNonNullElse(System.getenv("LOG_PATH"), "app.log");

        AppLogger.setLogFile(Path.of(logPath));
        new RentalTracker("jdbc:sqlite:" + dbPath).start();
    }
}