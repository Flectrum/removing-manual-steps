package tech.kood.rentaltracker.infrastructure;

import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class DatabaseConnectionTest {

    @Test
    void shouldThrowExceptionWhenConnectionFails() {
        Path invalidPath = tempDir.resolve("missing-folder/test.db");

        DatabaseConnection databaseConnection = new DatabaseConnection("jdbc:sqlite:" + invalidPath.toString());

        RuntimeException exception = assertThrows(RuntimeException.class, () -> databaseConnection.connect());
        assertEquals("Database connection failed", exception.getMessage());
        assertTrue(exception.getCause() instanceof SQLException);
        SQLException sqLException = (SQLException) exception.getCause();
        assertEquals(14, sqLException.getErrorCode());

    }

    @Test
    void shouldConnectToValidDatabase() {
        Path validPath = tempDir.resolve("test.db");
        DatabaseConnection databaseConnection = new DatabaseConnection("jdbc:sqlite:" + validPath.toString());
        databaseConnection.connect();
        try {
            assertNotNull(databaseConnection.getConnection());
        } finally {
            databaseConnection.close();
        }

    }

    @Test
    void shouldInitializeDatabaseTables() throws SQLException {
        Path dbPath = tempDir.resolve("schema-test.db");
        DatabaseConnection databaseConnection = new DatabaseConnection("jdbc:sqlite:" + dbPath.toString());
        databaseConnection.connect();
        try {
            databaseConnection.initializeDatabase();

            String sql = "SELECT name FROM sqlite_master WHERE type = 'table'";

            try (Statement statement = databaseConnection.getConnection().createStatement()) {
                try (ResultSet results = statement.executeQuery(sql)) {

                    List<String> tableNames = new ArrayList<>();
                    while (results.next()) {
                        tableNames.add(results.getString("name"));

                    }
                    assertTrue(tableNames.contains("users"));
                    assertTrue(tableNames.contains("listed_items"));
                    assertTrue(tableNames.contains("rentals"));
                }
            }
        } finally {
            databaseConnection.close();
        }

    }

    @Test
    void shouldAllowClosingWithoutConnection() {
        DatabaseConnection databaseConnection = new DatabaseConnection(
                "jdbc:sqlite:" + tempDir.resolve("close-test.db").toString());

        assertDoesNotThrow(() -> databaseConnection.close());

    }

    @Test
    void shouldFailInitializationWhenConnectionIsClosed() {
        Path dbPath = tempDir.resolve("closed-test.db");
        DatabaseConnection databaseConnection = new DatabaseConnection("jdbc:sqlite:" + dbPath.toString());

        databaseConnection.connect();
        databaseConnection.close();

        RuntimeException exception = assertThrows(RuntimeException.class,
                () -> databaseConnection.initializeDatabase());
        assertEquals("Failed to execute or initialize the database schema", exception.getMessage());
    }

    @Test
    void shouldThrowExceptionWhenClosingConnectionFails() throws SQLException {
        DatabaseConnection databaseConnection = new DatabaseConnection("jdbc:sqlite::memory:") {
            @Override
            protected void closeConnection() throws SQLException {
                throw new SQLException("Simulated close failure");
            }
        };
        databaseConnection.connect();
        try {
            RuntimeException exception = assertThrows(RuntimeException.class, () -> databaseConnection.close());
            assertEquals("Failed to close database connection", exception.getMessage());
            assertTrue(exception.getCause() instanceof SQLException);

        } finally {
            databaseConnection.getConnection().close();
        }
    }

    @TempDir

    Path tempDir;
}
