package tech.kood.rentaltracker.exception;

import java.sql.SQLException;
import java.util.LinkedHashMap;

import org.sqlite.SQLiteException;

import tech.kood.rentaltracker.infrastructure.AppLogger;

public class DatabaseExceptionHandler {

    private DatabaseExceptionHandler() {
    }

    public static RuntimeException handle(SQLException e, String operation, String message) {
        if (e instanceof SQLiteException) {
            int code = ((SQLiteException) e).getResultCode().code;
            String constraint = constraintName(code);
            if(!"unknown".equals(constraint)) {
                LinkedHashMap<String, Object> context = new LinkedHashMap<>();
                context.put("op", operation);
                context.put("error", "constraint_violation");
                context.put("constraint", constraint);
                context.put("reason", String.valueOf(e.getMessage()));
                AppLogger.error("db.query", context);
                return new ConstraintViolationException(message, e);
            }
        }
        LinkedHashMap<String, Object> context = new LinkedHashMap<>();
        context.put("op", operation);
        context.put("error", "persistence");
        context.put("reason", String.valueOf(e.getMessage()));
        AppLogger.error("db.query", context);
        return new PersistenceException(message, e);
    }

    private static String constraintName(int code) {
        return switch (code) {
            case 275 -> "check";
            case 787 -> "foreign_key";
            case 2067 -> "unique";
            case 1299 -> "not_null";
            default -> "unknown";
        };
    }
}
