package tech.kood.rentaltracker.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import tech.kood.rentaltracker.exception.ValidationException;
import tech.kood.rentaltracker.infrastructure.AppLogger;
import tech.kood.rentaltracker.infrastructure.DatabaseConnection;
import tech.kood.rentaltracker.model.User;
import tech.kood.rentaltracker.repository.UserRepository;
import tech.kood.rentaltracker.repository.impl.UserRepositoryImpl;

public class UserServiceTest {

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
    void shouldRegisterMultipleUsers() {
        DatabaseConnection db = new DatabaseConnection("jdbc:sqlite::memory:");
        db.connect();
        try {
            db.initializeDatabase();
            UserRepositoryImpl repository = new UserRepositoryImpl(db.getConnection());
            UserService userService = new UserService(repository);

            User owner = userService.register("Alex", "Abinofsocks");
            assertEquals("Alex", owner.getName());
            User secondOwner = userService.register("David", "Alexisisacat");
            assertEquals("David", secondOwner.getName());
            assertNotEquals(owner.getId(), secondOwner.getId());
            try (Statement statement = db.getConnection().createStatement()) {
                try (ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM users;")) {

                    result.next();
                    assertEquals(2, result.getInt(1));
                }

            } catch (SQLException e) {
                throw new RuntimeException("Failed to count users", e);

            }

        } finally {
            db.close();
        }

    }

    @Test
    void shouldRememberOwnerAfterReopeningDatabase() {
        Path dbFile = tempDir.resolve("test.db");
        DatabaseConnection db = new DatabaseConnection("jdbc:sqlite:" + dbFile.toString());
        try {
            db.connect();
            db.initializeDatabase();

            UserRepositoryImpl repository = new UserRepositoryImpl(db.getConnection());

            UserService userService = new UserService(repository);

            userService.register("Alex", "ThisisAlexis1");
        } finally {
            db.close();

        }

        DatabaseConnection reopenDb = new DatabaseConnection("jdbc:sqlite:" + dbFile.toString());
        try {
            reopenDb.connect();
            reopenDb.initializeDatabase();

            UserRepositoryImpl reopenedRepository = new UserRepositoryImpl(reopenDb.getConnection());
            UserService reopenedUserService = new UserService(reopenedRepository);
            User login = reopenedUserService.login("Alex", "ThisisAlexis1");

            Optional<User> savedOwner = reopenedRepository.findByName("Alex");

            assertTrue(savedOwner.isPresent());
            assertEquals("Alex", savedOwner.get().getName());
            assertEquals("Alex", login.getName());
            try (Statement statement = reopenDb.getConnection().createStatement()) {
                try (ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM users;")) {
                    result.next();
                    assertEquals(1, result.getInt(1));
                }
            } catch (SQLException e) {
                throw new RuntimeException("Failed to count users", e);
            }

        } finally {
            reopenDb.close();
        }
    }

    @Test
    void shouldRejectNullPasswordHash() {
        UserRepository userRepository = new UserRepository() {

            @Override
            public User save(User user) {
                return null;
            }

            @Override
            public Optional<User> findByName(String name) {
                return Optional.of(new User("Alex"));
            }

            @Override
            public boolean existsByUsername(String username) {
                return false;
            }

            @Override
            public Optional<User> findFirstUser() {
                return Optional.empty();
            }

            @Override
            public Optional<User> findById(int id) {
                return Optional.empty();
            }
        };

        UserService userService = new UserService(userRepository);

        assertThrows(ValidationException.class, () -> userService.login("Alex", "Theworldiscoming"));

    }

    @Test
    void shouldRegisterUserSuccessfully() {
        DatabaseConnection db = new DatabaseConnection("jdbc:sqlite::memory:");
        db.connect();
        try {
            db.initializeDatabase();
            UserRepositoryImpl repository = new UserRepositoryImpl(db.getConnection());
            UserService userService = new UserService(repository);

            User owner = userService.register("Alex", "Goodday1238");
            assertEquals("Alex", owner.getName());
            assertTrue(owner.getId() > 0);

            assertNotNull(owner.getPasswordHash());
            assertNotEquals("Goodday1238", owner.getPasswordHash());
            Optional<User> savedUser = repository.findByName("Alex");
            assertTrue(savedUser.isPresent());
            assertEquals(owner.getPasswordHash(), savedUser.get().getPasswordHash());

        } finally {
            db.close();
        }
    }

    @Test
    void shouldLoginSuccessfully() {
        DatabaseConnection db = new DatabaseConnection("jdbc:sqlite::memory:");
        db.connect();
        try {
            db.initializeDatabase();
            UserRepositoryImpl repository = new UserRepositoryImpl(db.getConnection());
            UserService userService = new UserService(repository);

            User owner = userService.register("Alex", "Goodday1238");
            assertEquals("Alex", owner.getName());
            assertTrue(owner.getId() > 0);
            User loggedInUser = userService.login("Alex", "Goodday1238");
            assertEquals(owner.getId(), loggedInUser.getId());
            assertEquals("Alex", loggedInUser.getName());

        } finally {
            db.close();
        }
    }

    @Test
    void shouldRejectIncorrectPassword() {
        DatabaseConnection db = new DatabaseConnection("jdbc:sqlite::memory:");

        try {
            db.connect();
            db.initializeDatabase();

            UserRepositoryImpl repository = new UserRepositoryImpl(db.getConnection());

            UserService userService = new UserService(repository);

            userService.register("Alex", "Goodday1238");

            assertThrows(ValidationException.class, () -> userService.login("Alex", "goodmay234"));

        } finally {
            db.close();
        }

    }

    @Test
    void shouldRejectUnkownUsername() {
        DatabaseConnection db = new DatabaseConnection("jdbc:sqlite::memory:");
        try {
            db.connect();
            db.initializeDatabase();

            UserRepositoryImpl repository = new UserRepositoryImpl(db.getConnection());

            UserService userService = new UserService(repository);

            assertThrows(ValidationException.class, () -> userService.login("Alex", "goodmay234"));

        } finally {
            db.close();
        }
    }

    @Test
    void shouldRejectDuplicateUsername() {
        DatabaseConnection db = new DatabaseConnection("jdbc:sqlite::memory:");

        try {
            db.connect();
            db.initializeDatabase();

            UserRepositoryImpl repository = new UserRepositoryImpl(db.getConnection());

            UserService userService = new UserService(repository);

            userService.register("Alex", "Goodday1238");

            assertThrows(ValidationException.class, () -> userService.register("Alex", "goodmay234"));

        } finally {
            db.close();
        }

    }

    @Test
    void shouldRejectInvalidRegistrationInputs() {
        DatabaseConnection db = new DatabaseConnection("jdbc:sqlite::memory:");

        try {
            db.connect();
            db.initializeDatabase();

            UserRepositoryImpl repository = new UserRepositoryImpl(db.getConnection());

            UserService userService = new UserService(repository);

            assertThrows(ValidationException.class, () -> userService.register("Alex", ""));
            assertThrows(ValidationException.class, () -> userService.register("Alex", " "));
            assertThrows(ValidationException.class, () -> userService.register("", "goodmay234"));
            assertThrows(ValidationException.class, () -> userService.register("  ", "goodmay234"));
            assertThrows(ValidationException.class, () -> userService.register(null, "goodmay234"));
            assertThrows(ValidationException.class, () -> userService.register("Alex", null));

        } finally {
            db.close();
        }
    }

    @Test
    void shouldRejectInvalidLoginInputs() {
        DatabaseConnection db = new DatabaseConnection("jdbc:sqlite::memory:");

        try {
            db.connect();
            db.initializeDatabase();

            UserRepositoryImpl repository = new UserRepositoryImpl(db.getConnection());

            UserService userService = new UserService(repository);
            userService.register("Alex", "Goodday1238");

            assertThrows(ValidationException.class, () -> userService.login("Alex", ""));
            assertThrows(ValidationException.class, () -> userService.login("Alex", " "));
            assertThrows(ValidationException.class, () -> userService.login("", "goodmay234"));
            assertThrows(ValidationException.class, () -> userService.login("  ", "goodmay234"));
            assertThrows(ValidationException.class, () -> userService.login(null, "goodmay234"));
            assertThrows(ValidationException.class, () -> userService.login("Alex", null));

        } finally {
            db.close();
        }
    }

    @Test
    void shouldRejectBlankPasswordHash() {
        DatabaseConnection db = new DatabaseConnection("jdbc:sqlite::memory:");

        try {
            db.connect();
            db.initializeDatabase();

            UserRepositoryImpl repository = new UserRepositoryImpl(db.getConnection());

            UserService userService = new UserService(repository);

            User david = new User("David", "");

            repository.save(david);
            assertThrows(ValidationException.class, () -> userService.login("David", "Imsuperhappy13"));

        } finally {
            db.close();

        }

    }

    @Test
    void shouldGenerateDifferentPasswordHashes() {
        DatabaseConnection db = new DatabaseConnection("jdbc:sqlite::memory:");

        try {
            db.connect();
            db.initializeDatabase();

            UserRepositoryImpl repository = new UserRepositoryImpl(db.getConnection());

            UserService userService = new UserService(repository);
            User firstOwner = userService.register("Alex", "Goodday1238");

            User secondOwner = userService.register("Gerome", "Goodday1238");

            assertNotEquals(firstOwner.getPasswordHash(), secondOwner.getPasswordHash());

        } finally {
            db.close();
        }
    }

    @Test
    void shouldNeverLogPasswordsOrHashes() throws IOException {
        Path logFile = tempDir.resolve("auth-test.log");
        AppLogger.setLogFile(logFile);
        DatabaseConnection db = new DatabaseConnection("jdbc:sqlite::memory:");

        try {
            db.connect();
            db.initializeDatabase();

            UserRepositoryImpl repository = new UserRepositoryImpl(db.getConnection());
            UserService userService = new UserService(repository);

            String password = "GreatKingEmporer";
            User mattias = userService.register("mattias", password);
            userService.login("mattias", password);

            String wrongPassword = "Notmattias";
            assertThrows(ValidationException.class, () -> userService.login("mattias", wrongPassword));

            String logs = Files.readString(logFile);
            assertFalse(logs.contains(mattias.getPasswordHash()));
            assertFalse(logs.contains(password));
            assertFalse(logs.contains(wrongPassword));
            assertTrue(logs.contains("user.registered"));
            assertTrue(logs.contains("user.login "));
            assertTrue(logs.contains("user.login.failed"));

        } finally {
            Path defaultLog = Path.of("app.log");
            AppLogger.setLogFile(defaultLog);
            db.close();
        }
    }
}
