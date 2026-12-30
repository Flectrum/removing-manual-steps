package tech.kood.rentaltracker.exception;

import org.sqlite.SQLiteException;
import tech.kood.rentaltracker.infrastructure.AppLogger;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

public class DatabaseExceptionHandler {

    private DatabaseExceptionHandler() {
    }

    public static RuntimeException handle(SQLException e, String operation, String message) {
        if (e instanceof SQLiteException) {
            int code = ((SQLiteException) e).getResultCode().code;
            if(code == 275 || code == 787 || code == 2067 || code == 1299) {
                LinkedHashMap<String, Object> context = new LinkedHashMap<>();
                context.put("op", operation);
                context.put("error", "constraint_violation");
                AppLogger.warn("db.query", context);
                return new ConstraintViolationException(message, e);
            }
        }
        AppLogger.error("db.connection", Map.of("op", operation));
        return new PersistenceException(message, e);
    }
}
