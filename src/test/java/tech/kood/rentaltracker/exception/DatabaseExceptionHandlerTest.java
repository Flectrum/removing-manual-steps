package tech.kood.rentaltracker.exception;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.sqlite.SQLiteException;
import tech.kood.rentaltracker.enums.ItemStatus;
import tech.kood.rentaltracker.enums.RentalStatus;
import tech.kood.rentaltracker.infrastructure.AppLogger;
import tech.kood.rentaltracker.infrastructure.DatabaseConnection;
import tech.kood.rentaltracker.model.Item;
import tech.kood.rentaltracker.model.Rental;
import tech.kood.rentaltracker.model.User;
import tech.kood.rentaltracker.repository.ItemRepository;
import tech.kood.rentaltracker.repository.RentalRepository;
import tech.kood.rentaltracker.repository.UserRepository;
import tech.kood.rentaltracker.repository.impl.ItemRepositoryImpl;
import tech.kood.rentaltracker.repository.impl.RentalRepositoryImpl;
import tech.kood.rentaltracker.repository.impl.UserRepositoryImpl;
import tech.kood.rentaltracker.TestUsers;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static tech.kood.rentaltracker.util.DateTimeUtils.FORMATTER;

class DatabaseExceptionHandlerTest {

    DatabaseConnection databaseConnection;
    Connection connection;
    @TempDir
    Path tempDir;
    RentalRepository rentalRepository;
    UserRepository userRepository;
    ItemRepository itemRepository;
    User ownerFromDb;
    User renterFromDb;
    Item itemFromDb;

    @BeforeEach
    void setUp() {
        String temp = tempDir.resolve("test.db").toString();
        AppLogger.setLogFile(tempDir.resolve("test.log"));
        databaseConnection = new DatabaseConnection("jdbc:sqlite:" + temp);
        databaseConnection.connect();
        connection = databaseConnection.getConnection();
        databaseConnection.initializeDatabase();
        userRepository = new UserRepositoryImpl(connection);
        itemRepository = new ItemRepositoryImpl(connection);
        rentalRepository = new RentalRepositoryImpl(connection);
        User owner = new User("Owner", TestUsers.PASSWORD_HASH);
        ownerFromDb = userRepository.save(owner);
        User renter = new User("Renter", TestUsers.PASSWORD_HASH);
        renterFromDb = userRepository.save(renter);
        Item item = new Item(ownerFromDb, "item", "description", 5);
        item.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item);
        itemFromDb = itemRepository.findById(1).orElseThrow();
    }

    @AfterEach
    void clear() {
        databaseConnection.close();
        AppLogger.setLogFile(Path.of("app.log"));
    }

    @Test
    void handleMustReturnConstraintViolationExceptionWhenErrorCodeIs2067() throws SQLException {
        User user = new User("User", TestUsers.PASSWORD_HASH);
        String query = "INSERT INTO users(username, password) values (?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(query)) {
            statement.setString(1, user.getName());
            statement.setString(2, TestUsers.PASSWORD_HASH);
            statement.executeUpdate();
            SQLiteException exception = assertThrows(SQLiteException.class, () -> {
                try (PreparedStatement statement1 = connection.prepareStatement(query)) {
                    statement1.setString(1, user.getName());
                    statement1.setString(2, TestUsers.PASSWORD_HASH);
                    statement1.executeUpdate();
                }
            });

            assertEquals(2067, exception.getResultCode().code);

            assertInstanceOf(ConstraintViolationException.class,
                    DatabaseExceptionHandler.handle(exception, "test", exception.getMessage()));
        }

    }

    @Test
    void handleMustReturnConstraintViolationExceptionWhenErrorCodeIs1299() throws SQLException {
        User user = new User(null);
        String query = "INSERT INTO users(username, password) values (?,?)";
        SQLiteException exception = assertThrows(SQLiteException.class, () -> {
            try (PreparedStatement statement1 = connection.prepareStatement(query)) {
                statement1.setString(1, user.getName());
                statement1.setString(2, TestUsers.PASSWORD_HASH);
                statement1.executeUpdate();
            }
        });

        assertEquals(1299, exception.getResultCode().code);
        assertInstanceOf(ConstraintViolationException.class,
                DatabaseExceptionHandler.handle(exception, "test", exception.getMessage()));
    }

    @Test
    void handleMustReturnConstraintViolationExceptionWhenErrorCodeIs787() throws SQLException {
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(2);
        Item item = new Item(12, ownerFromDb, "Item", "Description", 2, ItemStatus.AVAILABLE, start);
        Rental rental = new Rental(item, renterFromDb, start, end);
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO rentals(item_id, renter_id, start_time, end_time) " +
                        "values (?,?,?,?)")) {
            statement.setInt(1, rental.getItem().getId());
            statement.setInt(2, rental.getRenter().getId());
            statement.setString(3, rental.getStartTime().format(FORMATTER));
            statement.setString(4, rental.getEndTime().format(FORMATTER));
            SQLiteException exception = assertThrows(SQLiteException.class, statement::executeUpdate);
            assertEquals(787, exception.getResultCode().code);
            assertInstanceOf(ConstraintViolationException.class,
                    DatabaseExceptionHandler.handle(exception, "test", exception.getMessage()));

        }
    }

    @Test
    void handleMustReturnConstraintViolationExceptionWhenErrorCodeIs275() throws SQLException {
        String restrictedRentalStatus = "PENDING";
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(2);
        Rental rental = new Rental(itemFromDb, renterFromDb, start, end);
        rentalRepository.save(rental);
        Rental rentalFromDb = rentalRepository.findAll().getFirst();
        assertEquals(RentalStatus.ACTIVE, rentalFromDb.getStatus());
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE rentals " +
                        "SET status = ? " +
                        "WHERE rental_id = ?")) {
            statement.setString(1, restrictedRentalStatus);
            statement.setInt(2, rentalFromDb.getId());
            SQLiteException exception = assertThrows(SQLiteException.class, statement::executeUpdate);
            assertEquals(275, exception.getResultCode().code);
            assertInstanceOf(ConstraintViolationException.class,
                    DatabaseExceptionHandler.handle(exception, "test", exception.getMessage()));

        }
    }
}