package tech.kood.rentaltracker.service;

import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import tech.kood.rentaltracker.exception.PersistenceException;
import tech.kood.rentaltracker.exception.ValidationException;
import tech.kood.rentaltracker.infrastructure.DatabaseConnection;
import tech.kood.rentaltracker.model.User;
import tech.kood.rentaltracker.repository.UserRepository;
import tech.kood.rentaltracker.repository.impl.UserRepositoryImpl;

public class UserServiceTest {

    @Test
    void shouldCreateOwnerOnFirstLaunch() {
        DatabaseConnection db = new DatabaseConnection("jdbc:sqlite::memory:");
        db.connect();
        try {
            db.initializeDatabase();
            UserRepositoryImpl repository = new UserRepositoryImpl(db.getConnection());
            UserService userService = new UserService(repository);

            User owner = userService.getOrCreateOwner("Alex");
            assertEquals("Alex", owner.getName());
            User secondOwner = userService.getOrCreateOwner("David");
            assertEquals("Alex", secondOwner.getName());
            try (Statement statement = db.getConnection().createStatement()) {
                try (ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM users;")) {

                    result.next();
                    assertEquals(1, result.getInt(1));
                }

            } catch (SQLException e) {
                throw new RuntimeException("Failed to count users", e);

            }

        } finally {
            db.close();
        }

    }

    @TempDir
    Path tempDir;

    @Test
    void shouldRememberOwnerAfterReopeningDatabase() {
        Path dbFile = tempDir.resolve("test.db");
        DatabaseConnection db = new DatabaseConnection("jdbc:sqlite:" + dbFile.toString());
        try {
            db.connect();
            db.initializeDatabase();

            UserRepositoryImpl repository = new UserRepositoryImpl(db.getConnection());

            UserService userService = new UserService(repository);

            userService.getOrCreateOwner("Alex");
        } finally {
            db.close();

        }

        DatabaseConnection reopenDb = new DatabaseConnection("jdbc:sqlite:" + dbFile.toString());
        try {
            reopenDb.connect();
            reopenDb.initializeDatabase();

            UserRepositoryImpl reopenedRepository = new UserRepositoryImpl(reopenDb.getConnection());
            UserService reopenedUserService = new UserService(reopenedRepository);
            User secondOwner = reopenedUserService.getOrCreateOwner("David");

            Optional<User> savedOwner = reopenedRepository.findByName("Alex");

            assertTrue(savedOwner.isPresent());
            assertEquals("Alex", savedOwner.get().getName());
            assertEquals("Alex", secondOwner.getName());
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
    void createUserShouldThrowValidationException() {
        Path dbFile = tempDir.resolve("test.db");
        DatabaseConnection db = new DatabaseConnection("jdbc:sqlite:" + dbFile.toString());
        try {
            db.connect();
            db.initializeDatabase();

            UserRepositoryImpl repository = new UserRepositoryImpl(db.getConnection());

            UserService userService = new UserService(repository);

            userService.createUser("Alex");
            assertThrows(ValidationException.class, () -> userService.createUser("Alex"));
        } finally {
            db.close();

        }
    }

    @Test
    void getOrCreateOwnerShouldThrowPersistenceException() {
        Path dbFile = tempDir.resolve("test.db");
        DatabaseConnection db = new DatabaseConnection("jdbc:sqlite:" + dbFile.toString());
        try {
            db.connect();

            UserRepository userRepository = new UserRepository() {


                @Override
                public User save(User user) {
                    return null;
                }

                @Override
                public Optional<User> findByName(String name) {
                    return Optional.empty();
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

            assertThrows(PersistenceException.class, () -> userService.getOrCreateOwner("Alex"));
        } finally {
            db.close();
        }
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
    void shouldRejectMissingPasswordHash() {
        DatabaseConnection db = new DatabaseConnection("jdbc:sqlite::memory:");

        try {
            db.connect();
            db.initializeDatabase();

            UserRepositoryImpl repository = new UserRepositoryImpl(db.getConnection());

            UserService userService = new UserService(repository);

            userService.createUser("Alex");
            assertThrows(ValidationException.class, () -> userService.login("Alex", "idaviruma"));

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

            assertNotEquals(firstOwner.getPasswordHash (), secondOwner.getPasswordHash());
            
        } finally {
            db.close();
        }
    }

}
