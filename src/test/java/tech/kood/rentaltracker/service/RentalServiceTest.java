package tech.kood.rentaltracker.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tech.kood.rentaltracker.enums.ItemStatus;
import tech.kood.rentaltracker.enums.RentalStatus;
import tech.kood.rentaltracker.exception.EntityNotFoundException;
import tech.kood.rentaltracker.exception.PersistenceException;
import tech.kood.rentaltracker.exception.RentalTrackerException;
import tech.kood.rentaltracker.exception.ValidationException;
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

import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Rental service tests")
class RentalServiceTest {
    RentalService rentalService;
    RentalRepository rentalRepository;
    ItemRepository itemRepository;
    UserRepository userRepository;
    DatabaseConnection databaseConnection;
    ItemService itemService;
    Connection connection;
    User ownerFromDb;
    User renterFromDb;
    Item itemFromDb;
    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        String temp = tempDir.resolve("test.db").toString();
        AppLogger.setLogFile(tempDir.resolve("test.log"));
        databaseConnection = new DatabaseConnection("jdbc:sqlite:" + temp);
        databaseConnection.connect();
        databaseConnection.initializeDatabase();
        connection = databaseConnection.getConnection();
        rentalRepository = new RentalRepositoryImpl(connection);
        userRepository = new UserRepositoryImpl(connection);
        itemRepository = new ItemRepositoryImpl(connection);
        rentalService = new RentalService(connection, rentalRepository, itemRepository);
        User owner = new User("Owner", TestUsers.PASSWORD_HASH);
        ownerFromDb = userRepository.save(owner);
        User renter = new User("Renter", TestUsers.PASSWORD_HASH);
        renterFromDb = userRepository.save(renter);
        itemService = new ItemService(itemRepository, rentalRepository);
        Item item = new Item(ownerFromDb, "item", "description", 5);
        item.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item);
        itemFromDb = itemRepository.findById(1).orElseThrow();
    }

    @AfterEach
    void clean() {
        databaseConnection.close();
        AppLogger.setLogFile(Path.of("app.log"));
    }

    @Test
    @DisplayName("recordARental Should Create A Rental")
    void recordARentalShouldCreateARental() {
        List<Rental> rentalList = rentalService.findAllActiveRentalsSortedByDueDate(ownerFromDb);
        assertEquals(0, rentalList.size());
        rentalService.recordARental(renterFromDb, 2, itemFromDb.getId());
        List<Rental> rentalList1 = rentalService.findAllActiveRentalsSortedByDueDate(ownerFromDb);
        assertEquals(1, rentalList1.size());
    }

    @Test
    @DisplayName("recordARental Should Set Item Status To Rented")
    void recordARentalShouldSetItemStatusToRented() {
        assertEquals(ItemStatus.AVAILABLE, itemFromDb.getStatus());
        rentalService.recordARental(renterFromDb, 2, itemFromDb.getId());
        Item item = itemService.getItem(itemFromDb.getId());
        assertEquals(ItemStatus.RENTED, item.getStatus());
    }

//    @Test
//    @DisplayName("recordARental Should Create New User")
//    void recordARentalShouldCreateNewUser() {
//        Optional<User> user = userRepository.findByName("Renter");
//        assertTrue(user.isEmpty());
//        rentalService.recordARental(renterFromDb, 2, itemFromDb.getId());
//        user = userRepository.findByName("Renter");
//        assertTrue(user.isPresent());
//    }

    @Test
    @DisplayName("recordARental Should Reuse Existing User")
    void recordARentalShouldReuseExistingUser() {
        String userName = "Bob";
        userRepository.save(new User(userName, TestUsers.PASSWORD_HASH));
        Optional<User> user = userRepository.findByName("Bob");
        assertTrue(user.isPresent());
        rentalService.recordARental(user.get(), 2, itemFromDb.getId());
        List<Rental> rentals = rentalService.findAllActiveRentalsSortedByDueDate(ownerFromDb);
        assertEquals(user.get().getId(), rentals.getFirst().getRenter().getId());
    }

    @Test
    @DisplayName("recordARental Should Set Correct End Time")
    void recordARentalShouldSetCorrectEndTime() {
        int duration = 120;
        rentalService.recordARental(renterFromDb, duration, itemFromDb.getId());
        List<Rental> rentals = rentalService.findAllActiveRentalsSortedByDueDate(ownerFromDb);
        Rental rental = rentals.getFirst();

        assertEquals(
                rental.getStartTime().plusDays(duration),
                rental.getEndTime()
        );

    }

    @Test
    @DisplayName("recordARental Should Reject Already Rented Item")
    void recordARentalShouldRejectAlreadyRentedItem() {
        rentalService.recordARental(renterFromDb, 2, itemFromDb.getId());
        RuntimeException exception = assertThrows(ValidationException.class, () -> {
            rentalService.recordARental(renterFromDb, 2, itemFromDb.getId());
        });
        assertEquals(1, rentalService.findAllActiveRentalsSortedByDueDate(ownerFromDb).size());
        assertEquals(ItemStatus.RENTED, itemRepository.findById(1).get().getStatus());
    }

    @Test
    @DisplayName("recordARental Should Reject Unlisted Item")
    void recordARentalShouldRejectUnlistedItem() {
        itemService.delist(ownerFromDb, itemFromDb.getId());
        Item item = itemService.getItem(itemFromDb.getId());
        RuntimeException exception = assertThrows(ValidationException.class, () -> {
            rentalService.recordARental(renterFromDb, 2, item.getId());
        });
        assertEquals(0, rentalService.findAllActiveRentalsSortedByDueDate(ownerFromDb).size());
        assertEquals(ItemStatus.UNLISTED, itemRepository.findById(1).get().getStatus());
    }

    @Test
    @DisplayName("recordARental Should Reject Zero Duration")
    void recordARentalShouldRejectZeroDuration() {
        RuntimeException exception = assertThrows(ValidationException.class, () -> {
            rentalService.recordARental(renterFromDb, 0, itemFromDb.getId());
        });
        assertEquals(0, rentalService.findAllActiveRentalsSortedByDueDate(ownerFromDb).size());
        assertEquals(ItemStatus.AVAILABLE, itemRepository.findById(1).get().getStatus());
    }

    @Test
    @DisplayName("recordARental Should Reject Negative Duration")
    void recordARentalShouldRejectNegativeDuration() {

        RuntimeException exception = assertThrows(ValidationException.class, () -> {
            rentalService.recordARental(renterFromDb, -12, itemFromDb.getId());
        });
        assertEquals(0, rentalService.findAllActiveRentalsSortedByDueDate(ownerFromDb).size());
        assertEquals(ItemStatus.AVAILABLE, itemRepository.findById(1).get().getStatus());
    }

    @Test
    void recordARentalShouldThrowValidationExceptionIfOwnerIsRenter() {
        int itemId = 1;
        assertEquals(ownerFromDb.getId(), itemService.getItem(itemId).getOwner().getId());
        ValidationException exception = assertThrows(ValidationException.class,
        () -> rentalService.recordARental(ownerFromDb, 12, itemId));
        assertEquals("You cannot rent your own item.", exception.getMessage());
    }

    @Test
    @DisplayName("confirmAReturn Should Close Rental")
    void confirmAReturnShouldCloseRental() {
        rentalService.recordARental(renterFromDb, 12, itemFromDb.getId());
        List<Rental> rentals = rentalService.findAllActiveRentalsSortedByDueDate(ownerFromDb);
        Rental rental = rentals.getFirst();
        assertEquals(RentalStatus.ACTIVE, rental.getStatus());
        rentalService.confirmAReturn(ownerFromDb, rental.getId());
        List<Rental> rentalClosedList = rentalRepository.findByStatus(RentalStatus.CLOSED);
        Rental closedRental = rentalClosedList.getFirst();
        assertEquals(rental.getId(), closedRental.getId());
        assertEquals(RentalStatus.CLOSED, closedRental.getStatus());
    }

    @Test
    @DisplayName("confirmAReturn Should Set Item Available")
    void confirmAReturnShouldSetItemAvailable() {
        rentalService.recordARental(renterFromDb, 12, itemFromDb.getId());
        List<Rental> rentals = rentalService.findAllActiveRentalsSortedByDueDate(ownerFromDb);
        Item item = itemService.getItem(itemFromDb.getId());
        Rental rental = rentals.getFirst();
        assertEquals(ItemStatus.RENTED, item.getStatus());
        rentalService.confirmAReturn(ownerFromDb, rental.getId());
        item = itemService.getItem(itemFromDb.getId());
        assertEquals(ItemStatus.AVAILABLE, item.getStatus());
    }

    @Test
    @DisplayName("confirmAReturn Should Set returnedAt")
    void confirmAReturnShouldSetReturnedAt() {
        rentalService.recordARental(renterFromDb, 12, itemFromDb.getId());
        List<Rental> rentals = rentalService.findAllActiveRentalsSortedByDueDate(ownerFromDb);
        Rental rental = rentals.getFirst();
        assertNull(rental.getReturnedAt());
        rentalService.confirmAReturn(ownerFromDb, rental.getId());
        rentals = rentalRepository.findByStatus(RentalStatus.CLOSED);
        rental = rentals.getFirst();
        assertNotNull(rental.getReturnedAt());
    }

    @Test
    @DisplayName("confirmAReturn Should Reject Closed Rental")
    void confirmAReturnShouldRejectClosedRental() {
        rentalService.recordARental(renterFromDb, 12, itemFromDb.getId());
        List<Rental> rentals = rentalService.findAllActiveRentalsSortedByDueDate(ownerFromDb);
        Rental rental = rentals.getFirst();
        assertNull(rental.getReturnedAt());
        rentalService.confirmAReturn(ownerFromDb, rental.getId());
        rentals = rentalRepository.findByStatus(RentalStatus.CLOSED);
        Rental closedRental = rentals.getFirst();
        Exception exception = assertThrows(ValidationException.class, () -> {
            rentalService.confirmAReturn(ownerFromDb, closedRental.getId());
        });
    }


    @Test
    @DisplayName("confirmAReturn Should Keep Item Unlisted")
    void confirmAReturnShouldKeepItemUnlisted() {
        rentalService.recordARental(renterFromDb, 12, itemFromDb.getId());
        List<Rental> rentals = rentalService.findAllActiveRentalsSortedByDueDate(ownerFromDb);
        Item item = itemService.getItem(itemFromDb.getId());
        Rental rental = rentals.getFirst();
        assertEquals(ItemStatus.RENTED, item.getStatus());
        itemService.delist(ownerFromDb, item.getId());
        rentalService.confirmAReturn(ownerFromDb, rental.getId());
        item = itemService.getItem(itemFromDb.getId());
        assertEquals(ItemStatus.UNLISTED, item.getStatus());
    }

    @Test
    @DisplayName("confirmAReturn Should Reject Item With Invalid Status")
    void confirmAReturnShouldRejectItemWithInvalidStatus() {
        rentalService.recordARental(renterFromDb, 12, itemFromDb.getId());
        List<Rental> rentals = rentalService.findAllActiveRentalsSortedByDueDate(ownerFromDb);
        Item item = itemService.getItem(itemFromDb.getId());
        Rental rental = rentals.getFirst();
        assertEquals(ItemStatus.RENTED, item.getStatus());
        item.setStatus(ItemStatus.AVAILABLE);
        itemRepository.update(item);
        assertThrows(ValidationException.class, () -> {
            rentalService.confirmAReturn(ownerFromDb, rental.getId());
        });
        assertEquals(ItemStatus.AVAILABLE, itemRepository.findById(itemFromDb.getId()).get().getStatus());
        assertEquals(1, rentalService.findAllActiveRentalsSortedByDueDate(ownerFromDb).size());
    }


    @Test
    void confirmAReturnShouldRollbackIfRentalUpdateFails() throws SQLException {
        rentalService.recordARental(renterFromDb, 2, itemFromDb.getId());
        String triggerQuery = "CREATE TRIGGER test_rollback_trigger\n" +
                "        BEFORE UPDATE ON rentals\n" +
                "        FOR EACH ROW\n" +
                "        BEGIN\n" +
                "        SELECT RAISE(ABORT, 'Test rollback');\n" +
                "        END;";
        try (PreparedStatement preparedStatement = connection.prepareStatement(triggerQuery)) {
            preparedStatement.execute();
        }
        List<Rental> rentals = rentalService.findAllActiveRentalsSortedByDueDate(ownerFromDb);
        assertEquals(1, rentals.size());
        Rental rental = rentals.getFirst();
        Item item = itemService.getItem(rental.getItem().getId());
        assertEquals(ItemStatus.RENTED, item.getStatus());
        assertThrows(PersistenceException.class, () -> {
            rentalService.confirmAReturn(ownerFromDb, rental.getId());
        });

        Rental rentalAfterRollback = rentalService.findAllActiveRentalsSortedByDueDate(ownerFromDb).getFirst();
        Item itemAfterRollBack = itemService.getItem(rentalAfterRollback.getItem().getId());
        assertEquals(RentalStatus.ACTIVE, rentalAfterRollback.getStatus());
        assertEquals(ItemStatus.RENTED, itemAfterRollBack.getStatus());
        assertNull(rentalAfterRollback.getReturnedAt());
    }

    @Test
    void recordARentalShouldHandleExceptionIfRestoringAutoCommitFails() {
        Connection failingConnection = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("setAutoCommit")
                            && Boolean.TRUE.equals(args[0])) {
                        throw new SQLException("Test autocommit exception");
                    }

                    return method.invoke(connection, args);
                });

        RentalService service = new RentalService(
                failingConnection,
                rentalRepository,
                itemRepository
        );

        assertThrows(PersistenceException.class, () -> service.recordARental(renterFromDb, 3, itemFromDb.getId()));

        assertEquals(1, rentalService.findAllActiveRentalsSortedByDueDate(ownerFromDb).size());

        assertEquals(ItemStatus.RENTED, itemService.getItem(itemFromDb.getId()).getStatus());


    }

    @Test
    void confirmAReturnShouldHandleExceptionIfRestoringAutoCommitFails() {
        Connection failingConnection = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("setAutoCommit")
                            && Boolean.TRUE.equals(args[0])) {
                        throw new SQLException("Test autocommit exception");
                    }

                    return method.invoke(connection, args);
                });

        RentalService service = new RentalService(
                failingConnection,
                rentalRepository,
                itemRepository
        );

        rentalService.recordARental(renterFromDb, 3, itemFromDb.getId());
        Rental rental = rentalService.findAllActiveRentalsSortedByDueDate(ownerFromDb).getFirst();

        assertThrows(PersistenceException.class, () -> service.confirmAReturn(ownerFromDb, rental.getId()));

        assertTrue(rentalService.findAllActiveRentalsSortedByDueDate(ownerFromDb).isEmpty());

        assertEquals(ItemStatus.AVAILABLE, itemService.getItem(itemFromDb.getId()).getStatus());
    }


    @Test
    void recordARentalShouldHandlePersistenceExceptionIfRollbackFailed() {
        Connection failedConnection = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("rollback")) {
                        throw new SQLException("Test rollback failure");
                    }
                    return method.invoke(connection, args);
                }
        );
        RentalService rentalServiceWithFailedConnection =
                new RentalService(failedConnection, rentalRepository, itemRepository);

        itemFromDb.setStatus(ItemStatus.UNLISTED);
        itemRepository.update(itemFromDb);
        itemFromDb = itemRepository.findById(itemFromDb.getId()).orElseThrow();
        RentalTrackerException exception = assertThrows(RentalTrackerException.class, () ->
                rentalServiceWithFailedConnection.recordARental(renterFromDb, 12, itemFromDb.getId()));

        assertEquals("Can't change status to RENTED", exception.getMessage());
        assertEquals(1, exception.getSuppressed().length);
        assertInstanceOf(
                PersistenceException.class,
                exception.getSuppressed()[0]
        );

    }

    @Test
    void findByIdShouldThrowEntityNotFoundExceptionIfRentalWithId5IsNotInDb() {
        EntityNotFoundException exception = assertThrows(EntityNotFoundException.class,
                () -> rentalService.findById(5));
        assertEquals("Rental not found", exception.getMessage());
    }

    @Test
    void confirmAReturnShouldThrowEntityNotFoundExceptionIfRentalWithId5IsNotInDb() {
        EntityNotFoundException exception = assertThrows(EntityNotFoundException.class,
                () -> rentalService.confirmAReturn(ownerFromDb, 5));
        assertEquals("Rental not found", exception.getMessage());
    }

    @Test
    void confirmAReturnShouldThrowValidationExceptionIfOwnerValidationFails() {
        rentalService.recordARental(renterFromDb, 2, itemFromDb.getId());
        ValidationException exception = assertThrows(ValidationException.class,
                () -> rentalService.confirmAReturn(renterFromDb, 1));
        assertEquals("You are not the owner of this item.", exception.getMessage());
    }

    @Test
    void confirmAReturnShouldThrowEntityNotFoundExceptionIfItemIsNull() throws SQLException {


        ItemRepository itemRepository1 = new ItemRepository() {
            @Override
            public int save(Item item) {
                return 0;
            }

            @Override
            public void update(Item item) {

            }

            @Override
            public Optional<Item> findById(int id) {
                return Optional.empty();
            }

            @Override
            public List<Item> findByStatus(ItemStatus itemStatus) {
                return List.of();
            }

            @Override
            public List<Item> findAllByOwnerId(int ownerId) {
                return List.of();
            }

            @Override
            public List<Item> findAllByStatusAndOwnerIdNot(ItemStatus itemStatus, int userId) {
                return List.of();
            }
        };

        rentalService.recordARental(renterFromDb, 2, itemFromDb.getId());
        RentalService rentalService1 = new RentalService(connection, rentalRepository, itemRepository1);
        EntityNotFoundException exception = assertThrows(EntityNotFoundException.class,
                ()-> rentalService1.confirmAReturn(ownerFromDb, 1));
        assertEquals("Item not found", exception.getMessage());
    }

    @Test
    void recordARentalShouldThrowEntityNotFoundExceptionIfItemIsNull() throws SQLException {


        ItemRepository itemRepository1 = new ItemRepository() {
            @Override
            public int save(Item item) {
                return 0;
            }

            @Override
            public void update(Item item) {

            }

            @Override
            public Optional<Item> findById(int id) {
                return Optional.empty();
            }

            @Override
            public List<Item> findByStatus(ItemStatus itemStatus) {
                return List.of();
            }

            @Override
            public List<Item> findAllByOwnerId(int ownerId) {
                return List.of();
            }

            @Override
            public List<Item> findAllByStatusAndOwnerIdNot(ItemStatus itemStatus, int userId) {
                return List.of();
            }
        };

        rentalService.recordARental(renterFromDb, 2, itemFromDb.getId());
        RentalService rentalService1 = new RentalService(connection, rentalRepository, itemRepository1);
        EntityNotFoundException exception = assertThrows(EntityNotFoundException.class,
                ()-> rentalService1.recordARental(renterFromDb, 1, 1));
        assertEquals("Item not found", exception.getMessage());
    }


    @Test
    void confirmAReturnShouldHandlePersistenceExceptionIfConnectionClosed() throws SQLException {
        connection.close();
        PersistenceException persistenceException = assertThrows(PersistenceException.class,
                () -> rentalService.recordARental(renterFromDb, 12, itemFromDb.getId()));
        assertEquals("Can't set autocommit to false", persistenceException.getMessage());
    }

    @Test
    void confirmAReturnShouldHandlePersistenceExceptionIfRollbackFailed() {
        Connection failedConnection = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("rollback")) {
                        throw new SQLException("Test rollback failure");
                    }
                    return method.invoke(connection, args);
                }
        );
        RentalService rentalServiceWithFailedConnection =
                new RentalService(failedConnection, rentalRepository, itemRepository);


        itemFromDb.setStatus(ItemStatus.AVAILABLE);
        rentalRepository.save(
                new Rental(itemFromDb, ownerFromDb, LocalDateTime.now(), LocalDateTime.now().plusDays(12)));

        Rental rentalFromDb = rentalService.findAllActiveRentalsSortedByDueDate(ownerFromDb).getFirst();

        RentalTrackerException exception = assertThrows(RentalTrackerException.class, () ->
                rentalServiceWithFailedConnection.confirmAReturn(ownerFromDb, rentalFromDb.getId()));

        assertEquals("Item status is already 'Available'", exception.getMessage());
        assertEquals(1, exception.getSuppressed().length);
        assertInstanceOf(
                PersistenceException.class,
                exception.getSuppressed()[0]
        );

    }

    @Test
    void recordARentalShouldRollbackIfCommitFails() {
        Connection failingConnection = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("commit")) {
                        throw new SQLException("Test commit exception");
                    }

                    return method.invoke(connection, args);
                });


        RentalService service = new RentalService(
                failingConnection,
                rentalRepository,
                itemRepository
        );

        Exception exception = assertThrows(PersistenceException.class, () -> service.recordARental(renterFromDb, 3, itemFromDb.getId()));

        assertEquals(SQLException.class, exception.getCause().getClass());

        assertEquals("Test commit exception", exception.getCause().getMessage());

        assertTrue(rentalService.findAllActiveRentalsSortedByDueDate(ownerFromDb).isEmpty());
        assertEquals(ItemStatus.AVAILABLE, itemService.getItem(itemFromDb.getId()).getStatus());
    }

    @Test
    void confirmAReturnShouldRollbackIfCommitFails() {
        Connection failingConnection = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("commit")) {
                        throw new SQLException("Test commit exception");
                    }

                    return method.invoke(connection, args);
                });

        RentalService service = new RentalService(
                failingConnection,
                rentalRepository,
                itemRepository
        );

        rentalService.recordARental(renterFromDb, 4, itemFromDb.getId());
        Rental rental = rentalService.findAllActiveRentalsSortedByDueDate(ownerFromDb).getFirst();

        Exception exception = assertThrows(PersistenceException.class, () -> service.confirmAReturn(ownerFromDb, rental.getId()));

        assertEquals(SQLException.class, exception.getCause().getClass());

        assertEquals("Test commit exception", exception.getCause().getMessage());

        assertEquals(1, rentalService.findAllActiveRentalsSortedByDueDate(ownerFromDb).size());
        assertEquals(ItemStatus.RENTED, itemService.getItem(itemFromDb.getId()).getStatus());

        Rental rentalAfterRollback = rentalService.findAllActiveRentalsSortedByDueDate(ownerFromDb).getFirst();
        assertEquals(RentalStatus.ACTIVE, rentalAfterRollback.getStatus());
        assertNull(rentalAfterRollback.getReturnedAt());

    }
}