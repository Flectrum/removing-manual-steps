package tech.kood.rentaltracker.infrastructure;

import java.io.IOException;
import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

public class DatabaseConnectionSchemaTest {

    @Test
    void shouldThrowExceptionWhenSchemaIsMissing() {
        DatabaseConnection databaseConnection = new DatabaseConnection("jdbc:sqlite::memory:", "missing-schema.sql");
        RuntimeException exception
                = assertThrows(RuntimeException.class, () -> databaseConnection.initializeDatabase());
        assertEquals("missing-schema.sql file not found", exception.getMessage());

    }

    @Test
    void shouldThrowExceptionWhenSchemaContainsInvalidSQL() {
        DatabaseConnection databaseConnection = new DatabaseConnection("jdbc:sqlite::memory:", "invalid-schema.sql");
        databaseConnection.connect();
        try {
            RuntimeException exception
                    = assertThrows(RuntimeException.class, () -> databaseConnection.initializeDatabase());
            assertEquals("Failed to execute or initialize the database schema", exception.getMessage());

        } finally {
            databaseConnection.close();
        }
    }

    @Test
    void shouldThrowExceptionWhenSchemaReadingFails() {
        InputStream failingStream = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("Simulated read failure");

            }
        };
        DatabaseConnection databaseConnection = new DatabaseConnection("jdbc:sqlite::memory:") {
            @Override
            protected InputStream openSchemaStream() {
                return failingStream;
            }
        };
        RuntimeException exception
                = assertThrows(RuntimeException.class, () -> databaseConnection.initializeDatabase());
        assertEquals("Failed to read schema.sql", exception.getMessage());
        assertTrue(exception.getCause() instanceof IOException);
    }
}
