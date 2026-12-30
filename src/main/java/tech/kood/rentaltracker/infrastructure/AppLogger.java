package tech.kood.rentaltracker.infrastructure;

import tech.kood.rentaltracker.enums.LogLevel;
import java.util.Map;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.StringJoiner;

public class AppLogger {

    private AppLogger() {}

    private static Path logFile = Path.of("app.log");

    public static String format(LogLevel level, String event, Map<String, Object> context) {
        StringBuilder sb = new StringBuilder();
        sb.append(Instant.now().truncatedTo(ChronoUnit.SECONDS)).append(" | ").append(String.format("%-5s", level))
                .append(" | ").append(String.format("%-22s", event));
        if (context != null && !context.isEmpty()) {
            StringJoiner joiner = new StringJoiner(" ");
            for (Map.Entry<String, Object> entry : context.entrySet()) {
                joiner.add(entry.getKey() + "=" + entry.getValue());
            }
            sb.append(" | ").append(joiner.toString());
        }
        return sb.toString().stripTrailing();
    }

    public static void info(String event, Map<String, Object> context) {
        log(LogLevel.INFO, event, context);
    }

    public static void info(String event) {
        log(LogLevel.INFO, event, null);
    }

    public static void warn(String event, Map<String, Object> context) {
        log(LogLevel.WARN, event, context);
    }

    public static void warn(String event) {
        log(LogLevel.WARN, event, null);
    }

    public static void error(String event, Map<String, Object> context) {
        log(LogLevel.ERROR, event, context);
    }

    public static void error(String event) {
        log(LogLevel.ERROR, event, null);
    }

    public static void setLogFile(Path path) {
        logFile = path;
    }

    private static void log(LogLevel level, String event, Map<String, Object> context) {
        try {
            Files.writeString(logFile, format(level, event, context) + System.lineSeparator(), StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND);
        } catch (IOException e) {
            System.err.println("Failed to write to log file: " + e.getMessage());
        }
    }
}
