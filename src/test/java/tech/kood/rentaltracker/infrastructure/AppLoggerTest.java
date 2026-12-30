package tech.kood.rentaltracker.infrastructure;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import java.util.Map;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.List;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import java.io.IOException;

import tech.kood.rentaltracker.enums.LogLevel;

public class AppLoggerTest {

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        AppLogger.setLogFile(tempDir.resolve("test.log"));
    }

    @AfterEach
    void tearDown() {
        AppLogger.setLogFile(Path.of("app.log"));
    }

    @Test
    void formatWithNullContextOnlyContainsThreeParts() {
        String log = AppLogger.format(LogLevel.INFO, "event", null);
        String[] parts = log.split(" \\| ");
        assertEquals(3, parts.length);
        assertEquals("INFO", parts[1].trim());
        assertEquals("event", parts[2].trim());
    }

    @Test
    void formatWithEmptyContextOnlyContainsThreeParts() {
        String log = AppLogger.format(LogLevel.INFO, "event", Map.of());
        String[] parts = log.split(" \\| ");
        assertEquals(3, parts.length);
        assertEquals("INFO", parts[1].trim());
        assertEquals("event", parts[2].trim());
    }

    @Test
    void formatWithContextContainsFourParts() {
        Map<String, Object> context = new LinkedHashMap<>();
        context.put("item_id", 7);
        context.put("owner_id", 5);
        String log = AppLogger.format(LogLevel.INFO, "event", context);
        String[] parts = log.split(" \\| ");
        assertEquals(4, parts.length);
        assertEquals("INFO", parts[1].trim());
        assertEquals("event", parts[2].trim());
        assertEquals("item_id=7 owner_id=5", parts[3].trim());
    }

    @Test
    void infoWarnErrorWriteToLogFile() throws IOException {
        AppLogger.info("info event");
        AppLogger.warn("warn event");
        AppLogger.error("error event");
        List<String> lines = Files.readAllLines(tempDir.resolve("test.log"));
        assertEquals(3, lines.size());
        assertEquals(3, Files.readAllLines(tempDir.resolve("test.log")).size());
        assertTrue(Files.readAllLines(tempDir.resolve("test.log")).get(0).contains("INFO"));
        assertTrue(Files.readAllLines(tempDir.resolve("test.log")).get(1).contains("WARN"));
        assertTrue(Files.readAllLines(tempDir.resolve("test.log")).get(2).contains("ERROR"));
    }

    @Test
    void logWithContextWritesToLogFile() throws IOException {
        Map<String, Object> context = new LinkedHashMap<>();
        context.put("item_id", 7);
        context.put("owner_id", 5);
        AppLogger.info("info event", context);
        AppLogger.warn("warn event", context);
        AppLogger.error("error event", context);
        List<String> lines = Files.readAllLines(tempDir.resolve("test.log"));
        assertEquals(3, lines.size());
        assertTrue(lines.get(0).contains("INFO"));
        assertTrue(lines.get(0).contains("info event"));
        assertTrue(lines.get(0).contains("item_id=7 owner_id=5"));
        assertTrue(lines.get(1).contains("WARN"));
        assertTrue(lines.get(1).contains("warn event"));
        assertTrue(lines.get(1).contains("item_id=7 owner_id=5"));
        assertTrue(lines.get(2).contains("ERROR"));
        assertTrue(lines.get(2).contains("error event"));
        assertTrue(lines.get(2).contains("item_id=7 owner_id=5"));
    }

    @Test
    void logFailsToWriteToLogFile() {
        AppLogger.setLogFile(tempDir);
        assertDoesNotThrow(() -> {
            AppLogger.info("info event");
        });
    }
}
