package tech.kood.rentaltracker.repository.impl;

import java.nio.file.Path;
import java.util.Optional;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.ResultSet;

import org.junit.jupiter.api.AfterEach;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.sqlite.SQLiteException;

import tech.kood.rentaltracker.exception.PersistenceException;
import tech.kood.rentaltracker.exception.ConstraintViolationException;
import tech.kood.rentaltracker.infrastructure.AppLogger;
import tech.kood.rentaltracker.infrastructure.DatabaseConnection;
import tech.kood.rentaltracker.model.User;
import java.sql.PreparedStatement;
import tech.kood.rentaltracker.TestUsers;

public class UserRepositoryImplTest {

    DatabaseConnection db;
    UserRepositoryImpl repository;
    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        Path dbFile = tempDir.resolve("test.db");
        AppLogger.setLogFile(tempDir.resolve("test.log"));
        db = new DatabaseConnection("jdbc:sqlite:" + dbFile.toString());
        db.connect();
        db.initializeDatabase();
        repository = new UserRepositoryImpl(db.getConnection());

    }

    @AfterEach
    void cleanUp() {
        db.close();
        AppLogger.setLogFile(Path.of("app.log"));
    }

    @Test
    void shouldSaveUserAndReturnGeneratedId() {
        User user = new User("Alex", TestUsers.PASSWORD_HASH);
        User savedUser = repository.save(user);
        assertTrue(savedUser.getId() > 0);
        assertEquals("Alex", savedUser.getName());
    }

    @Test
    void shouldFindUserByName() {

        User user = new User("Alex", TestUsers.PASSWORD_HASH);
        User firstUser = repository.save(user);
        Optional<User> foundUser = repository.findByName("Alex");
        assertTrue(foundUser.isPresent());
        assertEquals("Alex", foundUser.get().getName());
        assertEquals(firstUser.getId(), foundUser.get().getId());
    }

    @Test
    void shouldReturnEmptyWhenUserNotFound() {
        Optional<User> foundUser = repository.findByName("David");
        assertTrue(foundUser.isEmpty());
    }

    @Test
    void shouldReturnTrueWhenUsernameExists() {
        User user = new User("Alex", TestUsers.PASSWORD_HASH);
        repository.save(user);
        assertTrue(repository.existsByUsername("Alex"));

    }

    @Test
    void shouldReturnFalseWhenUsernameDoesNotExist() {
        assertFalse(repository.existsByUsername("David"));
    }

    @Test
    void shouldReturnEmptyWhenNoFirstUserExists() {
        Optional<User> firstUser = repository.findFirstUser();
        assertTrue(firstUser.isEmpty());
    }

    @Test
    void shouldReturnFirstSavedUser() {
        User user = new User("Alex", TestUsers.PASSWORD_HASH);
        repository.save(user);
        User secondUser = new User("David", TestUsers.PASSWORD_HASH);
        repository.save(secondUser);

        Optional<User> firstUser = repository.findFirstUser();
        assertTrue(firstUser.isPresent());
        assertEquals("Alex", firstUser.get().getName());

    }

    @Test
    void shouldThrowExceptionWhenSavingDuplicateUsername() {
        User user = new User("Alex", TestUsers.PASSWORD_HASH);
        repository.save(user);

        User duplicateUser = new User("Alex", TestUsers.PASSWORD_HASH);
        ConstraintViolationException exception = assertThrows(ConstraintViolationException.class,
                () -> repository.save(duplicateUser));
        assertTrue(exception.getCause() instanceof SQLiteException);
        SQLiteException sqLiteException = (SQLiteException) exception.getCause();
        assertEquals(2067, sqLiteException.getResultCode().code);

    }

    @Test
    void shouldRejectSaveWhenNoGeneratedIdIsReturned() throws SQLException {
        String sql = """
                CREATE TEMP TRIGGER ignore_user_insert
                BEFORE INSERT ON users
                BEGIN
                SELECT RAISE(IGNORE);
                END;
                """;
        try (Statement statement = db.getConnection().createStatement()) {
            statement.execute(sql);
        }
        User user = new User("Alex", TestUsers.PASSWORD_HASH);
        PersistenceException exception = assertThrows(PersistenceException.class, () -> repository.save(user));
        assertEquals("ID must be greater than 0", exception.getMessage());
    }

    @Test
    void shouldRejectSaveWhenGeneratedKeysAreEmpty() throws SQLException {
        String sql = "SELECT id FROM users WHERE 1 = 0";
        try (Statement statement = db.getConnection().createStatement();
                ResultSet emptyKeys = statement.executeQuery(sql)) {
            UserRepositoryImpl repositoryWithEmptyKeys = new UserRepositoryImpl(db.getConnection()) {
                @Override
                protected ResultSet getGeneratedKeys(PreparedStatement statement) throws SQLException {
                    return emptyKeys;

                }
            };
            User user = new User("Alex", TestUsers.PASSWORD_HASH);
            PersistenceException exception = assertThrows(PersistenceException.class,
                    () -> repositoryWithEmptyKeys.save(user));
            assertEquals("ID must be greater than 0", exception.getMessage());

        }
    }

    @Test
    void shouldThrowPersistenceExceptionWhenFindingFirstUserOnClosedConnection() throws SQLException {
        db.close();
        PersistenceException exception = assertThrows(PersistenceException.class, () -> repository.findFirstUser());
        assertEquals("Error occurred while finding first user", exception.getMessage());

    }

    @Test
    void shouldThrowPersistenceExceptionWhenFindingUserByNameOnClosedConnection() {
        db.close();
        PersistenceException exception = assertThrows(PersistenceException.class, () -> repository.findByName("Alex"));
        assertEquals("Error occurred while finding user with name: Alex", exception.getMessage());

    }

    @Test
    void shouldThrowPersistenceExceptionWhenCheckingUsernameOnClosedConnection() {
        db.close();
        PersistenceException exception = assertThrows(PersistenceException.class,
                () -> repository.existsByUsername("Alex"));
        assertEquals("Error occurred while finding user with name: Alex", exception.getMessage());

    }

    @Test
    void shouldFindUserById() {
        User user = new User("Daniil", TestUsers.PASSWORD_HASH);
        User savedUser = repository.save(user);
        Optional<User> foundUser = repository.findById(savedUser.getId());
        assertTrue(foundUser.isPresent());
        assertEquals("Daniil", foundUser.get().getName());
        assertEquals(savedUser.getId(), foundUser.get().getId());

    }

    @Test
    void shouldReturnEmptyWhenUserIdDoesNotExist() {
        Optional<User> foundUser = repository.findById(229);
        assertTrue(foundUser.isEmpty());
    }

    @Test
    void shouldThrowPersistenceExceptionWhenFindingUserByIdOnClosedConnection(){
        db.close();
        PersistenceException exception = assertThrows(PersistenceException.class,
                () -> repository.findById(234));
        assertEquals("Error occurred while finding user by id: 234", exception.getMessage());

    }

}
