package tech.kood.rentaltracker;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

class RentalTrackerTest {
    @TempDir
    Path tempDir;

    @Test
    void startShouldInitializeDatabaseAndExitMenu() throws Exception {
        Path dbFile = tempDir.resolve("test.db");
        String dbUrl = "jdbc:sqlite:" + dbFile;

        InputStream originalIn = System.in;
        System.setIn(new ByteArrayInputStream("Test\n5\n".getBytes()));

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
}
