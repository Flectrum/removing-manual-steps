package tech.kood.rentaltracker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import tech.kood.rentaltracker.infrastructure.AppLogger;

class RentalTrackerTest {
    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        AppLogger.setLogFile(tempDir.resolve("test.log"));
    }

    @AfterEach
    void cleanup() {
        AppLogger.setLogFile(Path.of("app.log"));
    }

    @Test
    void startShouldInitializeDatabaseAndExitMenu() throws Exception {
        Path dbFile = tempDir.resolve("test.db");
        String dbUrl = "jdbc:sqlite:" + dbFile;

        InputStream originalIn = System.in;
        System.setIn(new ByteArrayInputStream("2\nBob\ntest\n5\n".getBytes()));

        PrintStream originalOut = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        System.setOut(new PrintStream(output));
        String actualOutput;
        try {
            RentalTracker rentalTracker = new RentalTracker(dbUrl);

            rentalTracker.start();
            actualOutput = output.toString();
        } finally {
            System.setIn(originalIn);
            System.setOut(originalOut);
        }

        assertTrue(Files.exists(dbFile));
        assertTrue(actualOutput.contains("=== Rental tracker ==="));

        try (var connection = DriverManager.getConnection(dbUrl);
                Statement statement = connection.createStatement();
                ResultSet resultSet = statement.executeQuery("""
                        SELECT COUNT(*) FROM sqlite_master
                        WHERE type = 'table'
                        AND name IN ('users', 'listed_items', 'rentals')
                        """)) {

            assertTrue(resultSet.next());
            assertEquals(3, resultSet.getInt(1));
        }
    }

    @Test
    void startShouldThrowRuntimeException() throws Exception {
        Path dbFile = tempDir.resolve("test.db");
        String dbUrl = "jdbc:sqlite:" + dbFile;

        InputStream originalIn = System.in;
        System.setIn(new ByteArrayInputStream("".getBytes()));

        PrintStream originalErr = System.err;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        System.setErr(new PrintStream(output));
        String actualOutput;
        try {
            RentalTracker rentalTracker = new RentalTracker(dbUrl);

            rentalTracker.start();
            actualOutput = output.toString();
        } finally {
            System.setIn(originalIn);
            System.setErr(originalErr);
        }

        assertTrue(Files.exists(dbFile));
        assertTrue(actualOutput.contains("An error occurred. Details are in the log."));
    }

    @Test
    void startShouldHandlePersistenceException() {
        InputStream originalIn = System.in;
        System.setIn(new ByteArrayInputStream("".getBytes()));

        PrintStream originalErr = System.err;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        System.setErr(new PrintStream(output));
        String actualOutput;
        try {
            RentalTracker rentalTracker = new RentalTracker("jdbc:sqlite:/nonexistent-folder/app.db");
            rentalTracker.start();
            actualOutput = output.toString();
        } finally {
            System.setIn(originalIn);
            System.setErr(originalErr);
        }

        assertTrue(actualOutput.contains("Could not open the database. Details are in the log."));
    }
}
