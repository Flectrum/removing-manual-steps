package tech.kood.rentaltracker.repository.impl;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tech.kood.rentaltracker.enums.ItemStatus;
import tech.kood.rentaltracker.enums.RentalStatus;
import tech.kood.rentaltracker.exception.ConstraintViolationException;
import tech.kood.rentaltracker.exception.EntityNotFoundException;
import tech.kood.rentaltracker.exception.MappingException;
import tech.kood.rentaltracker.exception.PersistenceException;
import tech.kood.rentaltracker.infrastructure.AppLogger;
import tech.kood.rentaltracker.infrastructure.DatabaseConnection;
import tech.kood.rentaltracker.model.Item;
import tech.kood.rentaltracker.model.Rental;
import tech.kood.rentaltracker.model.User;
import tech.kood.rentaltracker.repository.ItemRepository;
import tech.kood.rentaltracker.repository.RentalRepository;
import tech.kood.rentaltracker.repository.UserRepository;
import tech.kood.rentaltracker.TestUsers;

import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static tech.kood.rentaltracker.util.DateTimeUtils.FORMATTER;

class RentalRepositoryImplTest {
    private RentalRepositoryImpl rentalRepository;
    UserRepository userRepository;
    ItemRepository itemRepository;
    DatabaseConnection databaseConnection;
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
        User owner = new User("Owner", TestUsers.PASSWORD_HASH);
        ownerFromDb = userRepository.save(owner);
        User renter = new User("Renter", TestUsers.PASSWORD_HASH);
        renterFromDb = userRepository.save(renter);
        Item item = new Item(ownerFromDb, "item", "description", 5);
        item.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item);
        itemFromDb = itemRepository.findById(1).get();
    }

    @AfterEach
    void clean() {
        databaseConnection.close();
        AppLogger.setLogFile(Path.of("app.log"));
    }


    @Test
    void saveShouldPersistRental() throws SQLException {
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(2);
        Rental newRental = new Rental(itemFromDb, renterFromDb, start, end);
        rentalRepository.save(newRental);
        Rental rental = rentalRepository.findAll().getFirst();
        assertEquals(itemFromDb.getId(), rental.getItem().getId());
        assertEquals(renterFromDb.getId(), rental.getRenter().getId());
        assertEquals(start.format(FORMATTER), rental.getStartTime().format(FORMATTER));
        assertEquals(end.format(FORMATTER), rental.getEndTime().format(FORMATTER));
        assertEquals(RentalStatus.ACTIVE, rental.getStatus());
        assertNull(rental.getReturnedAt());
    }

    @Test
    void updateShouldUpdateStatusAndReturnedAt() {
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(2);
        Rental rental = new Rental(itemFromDb, renterFromDb, start, end);
        rentalRepository.save(rental);
        Rental rentalFromDbBeforeUpdate = rentalRepository.findAll().getFirst();
        assertEquals(RentalStatus.ACTIVE, rentalFromDbBeforeUpdate.getStatus());
        assertNull(rentalFromDbBeforeUpdate.getReturnedAt());
        rentalFromDbBeforeUpdate.setStatus(RentalStatus.CLOSED);
        LocalDateTime returnedAt = LocalDateTime.now();
        rentalFromDbBeforeUpdate.setReturnedAt(returnedAt);
        rentalRepository.update(rentalFromDbBeforeUpdate);
        Rental rentalFromDbAfterUpdate = rentalRepository.findAll().getFirst();
        assertEquals(RentalStatus.CLOSED, rentalFromDbAfterUpdate.getStatus());
        assertEquals(returnedAt.format(FORMATTER), rentalFromDbAfterUpdate.getReturnedAt().format(FORMATTER));
    }

    @Test
    void findAllShouldReturnEmptyListWhenNoRentalsExist() {
        List<Rental> rentals = rentalRepository.findAll();
        assertTrue(rentals.isEmpty());
    }

    @Test
    void findAllShouldReturnAllRentals() {
        LocalDateTime start1 = LocalDateTime.now();
        LocalDateTime end1 = start1.plusDays(2);
        Rental rental1 = new Rental(itemFromDb, renterFromDb, start1, end1);


        User renterFromDb2 = userRepository.save(new User("Bob", TestUsers.PASSWORD_HASH));
        User ownerFromDb2 = userRepository.save(new User("George", TestUsers.PASSWORD_HASH));
        Item item2 = new Item(ownerFromDb2, "Hammer", "Good hammer", 12);

        item2.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item2);
        item2 = itemRepository.findById(2).get();
        LocalDateTime start2 = LocalDateTime.now();
        LocalDateTime end2 = start2.plusDays(7);

        Rental rental2 = new Rental(item2, renterFromDb2, start2, end2);

        User renterFromDb3 = userRepository.save(new User("Michael", TestUsers.PASSWORD_HASH));
        User ownerFromDb3 = userRepository.save(new User("Peter", TestUsers.PASSWORD_HASH));
        Item item3 = new Item(ownerFromDb3, "Table", "ordinary table", 8);

        item3.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item3);
        item3 = itemRepository.findById(3).get();
        LocalDateTime start3 = LocalDateTime.now();
        LocalDateTime end3 = start3.plusDays(1);
        Rental rental3 = new Rental(item3, renterFromDb3, start3, end3);

        rentalRepository.save(rental1);
        rentalRepository.save(rental2);
        rentalRepository.save(rental3);

        List<Rental> rentals = rentalRepository.findAll();

        assertEquals(3, rentals.size());

        assertEquals(renterFromDb.getId(), rentals.get(0).getRenter().getId());
        assertEquals(renterFromDb2.getId(), rentals.get(1).getRenter().getId());
        assertEquals(renterFromDb3.getId(), rentals.get(2).getRenter().getId());

        assertEquals("item", rentals.get(0).getItem().getName());
        assertEquals("Hammer", rentals.get(1).getItem().getName());
        assertEquals("Table", rentals.get(2).getItem().getName());

    }

    @Test
    void findByStatusShouldReturnOnlyRentalsWithStatusActive() {
        LocalDateTime start1 = LocalDateTime.now();
        LocalDateTime end1 = start1.plusDays(2);
        Rental rental1 = new Rental(itemFromDb, renterFromDb, start1, end1);


        User renterFromDb2 = userRepository.save(new User("Bob", TestUsers.PASSWORD_HASH));
        User ownerFromDb2 = userRepository.save(new User("George", TestUsers.PASSWORD_HASH));
        Item item2 = new Item(ownerFromDb2, "Hammer", "Good hammer", 12);

        item2.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item2);
        item2 = itemRepository.findById(2).get();
        int item2Id = item2.getId();
        LocalDateTime start2 = LocalDateTime.now();
        LocalDateTime end2 = start2.plusDays(7);

        Rental rental2 = new Rental(item2, renterFromDb2, start2, end2);

        User renterFromDb3 = userRepository.save(new User("Michael", TestUsers.PASSWORD_HASH));
        User ownerFromDb3 = userRepository.save(new User("Peter", TestUsers.PASSWORD_HASH));
        Item item3 = new Item(ownerFromDb3, "Table", "ordinary table", 8);


        item3.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item3);
        item3 = itemRepository.findById(3).get();
        LocalDateTime start3 = LocalDateTime.now();
        LocalDateTime end3 = start3.plusDays(1);
        Rental rental3 = new Rental(item3, renterFromDb3, start3, end3);

        rentalRepository.save(rental1);
        rentalRepository.save(rental2);
        rentalRepository.save(rental3);

        List<Rental> rentals = rentalRepository.findAll();
        rental2 = rentals.stream()
                .filter(r -> r.getItem().getId() == item2Id)
                .findFirst()
                .orElseThrow();
        rental2.setReturnedAt(LocalDateTime.now());
        rental2.setStatus(RentalStatus.CLOSED);
        rentalRepository.update(rental2);

        List<Rental> rentalsWithStatusClosed = rentalRepository.findByStatus(RentalStatus.CLOSED);
        assertEquals(1, rentalsWithStatusClosed.size());
        assertEquals(rental2.getId(), rentalsWithStatusClosed.getFirst().getId());
        assertEquals(RentalStatus.CLOSED, rentalsWithStatusClosed.getFirst().getStatus());


        List<Rental> rentalsWithStatusActive = rentalRepository.findByStatus(RentalStatus.ACTIVE);

        assertEquals(2, rentalsWithStatusActive.size());
        assertEquals(RentalStatus.ACTIVE, rentalsWithStatusActive.getFirst().getStatus());
        assertEquals(RentalStatus.ACTIVE, rentalsWithStatusActive.get(1).getStatus());
    }

    @Test
    void findByStatusShouldReturnEmptyListWhenNoRentalsWithRequestedStatusExist() {
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(12);
        Rental rental = new Rental(itemFromDb, renterFromDb, start, end);
        rentalRepository.save(rental);
        List<Rental> rentalsFromDb = rentalRepository.findAll();
        rental = rentalsFromDb.getFirst();
        rental.setStatus(RentalStatus.CLOSED);
        rental.setReturnedAt(LocalDateTime.now());
        rentalRepository.update(rental);
        List<Rental> rentals = rentalRepository.findByStatus(RentalStatus.ACTIVE);

        assertTrue(rentals.isEmpty());
    }

    @Test
    void hasActiveRentalShouldReturnTrueWhenActiveRentalExists() {
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(12);
        Rental rental = new Rental(itemFromDb, renterFromDb, start, end);
        rentalRepository.save(rental);
        Rental rentalFromDb = rentalRepository.findAll().getFirst();

        assertTrue(rentalRepository.hasActiveRental(rentalFromDb.getItem().getId()));
    }

    @Test
    void hasActiveRentalShouldReturnFalseWhenNoActiveRentalExists() {
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(12);
        Rental rental = new Rental(itemFromDb, renterFromDb, start, end);
        rentalRepository.save(rental);

        assertFalse(rentalRepository.hasActiveRental(12));
    }

    @Test
    void hasActiveRentalShouldReturnFalseWhenOnlyClosedRentalExists() {
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(12);
        Rental rental = new Rental(itemFromDb, renterFromDb, start, end);
        rentalRepository.save(rental);
        Rental rentalFromDb = rentalRepository.findAll().getFirst();
        rentalFromDb.setReturnedAt(LocalDateTime.now());
        rentalFromDb.setStatus(RentalStatus.CLOSED);
        rentalRepository.update(rentalFromDb);

        assertFalse(rentalRepository.hasActiveRental(rentalFromDb.getItem().getId()));
    }

    @Test
    void saveShouldThrowRuntimeExceptionWhenItemDoesNotExist() {
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(12);
        Item item = new Item(ownerFromDb, "Name", "Description", 3);
        Rental rental = new Rental(item, renterFromDb, start, end);
        assertThrows(RuntimeException.class, () -> rentalRepository.save(rental));
    }

    @Test
    void saveShouldThrowRuntimeExceptionWhenRenterDoesNotExist() {
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(12);
        User renter = new User("NotExist");
        Rental rental = new Rental(itemFromDb, renter, start, end);
        assertThrows(RuntimeException.class, () -> rentalRepository.save(rental));
    }

    @Test
    void saveShouldPreserveSQLExceptionAsCause() {
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(12);
        User renter = new User("NotExist");
        Rental rental = new Rental(itemFromDb, renter, start, end);
        ConstraintViolationException exception = assertThrows(ConstraintViolationException.class, () -> rentalRepository.save(rental));
        assertInstanceOf(SQLException.class, exception.getCause());
    }

    @Test
    void updateShouldThrowPersistenceExceptionWhenConnectionIsClosed() throws SQLException {
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(12);
        Rental rental = new Rental(itemFromDb, renterFromDb, start, end);
        rentalRepository.save(rental);
        Rental rentalFromDb = rentalRepository.findAll().getFirst();
        rentalFromDb.setStatus(RentalStatus.CLOSED);
        rentalFromDb.setReturnedAt(LocalDateTime.now());
        connection.close();
        assertThrows(PersistenceException.class, () -> {
            rentalRepository.update(rentalFromDb);
        });
    }

    @Test
    void findAllShouldThrowPersistenceExceptionWhenConnectionIsClosed() throws SQLException {
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(12);
        Rental rental = new Rental(itemFromDb, renterFromDb, start, end);
        rentalRepository.save(rental);
        connection.close();
        assertThrows(PersistenceException.class, () -> {
            rentalRepository.findAll();
        });
    }

    @Test
    void hasActiveRentalShouldThrowPersistenceExceptionWhenConnectionIsClosed() throws SQLException {
        connection.close();
        assertThrows(PersistenceException.class, () -> {
            rentalRepository.hasActiveRental(12);
        });
    }

    @Test
    void findByStatusShouldThrowPersistenceExceptionWhenConnectionIsClosed() throws SQLException {
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(12);
        Rental rental = new Rental(itemFromDb, renterFromDb, start, end);
        rentalRepository.save(rental);
        connection.close();
        assertThrows(PersistenceException.class, () -> {
            rentalRepository.findByStatus(RentalStatus.ACTIVE);
        });
    }

    @Test
    void findByIdShouldThrowSQLException() throws SQLException {
        connection.close();
        assertThrows(PersistenceException.class, () -> rentalRepository.findById(1));
    }

    @Test
    void findAllByStatusAndOwnerIdShouldThrowSqlException() throws SQLException {
        connection.close();
        assertThrows(PersistenceException.class, () -> rentalRepository.findAllByStatusAndOwnerId(RentalStatus.ACTIVE, 1));
    }

    @Test
    void updateShouldThrowEntityNotFoundException() {
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(12);

        Rental rental = new Rental(1, itemFromDb, renterFromDb, start, end, end, RentalStatus.ACTIVE);
        Exception exception = assertThrows(EntityNotFoundException.class, () -> rentalRepository.update(rental));
        assertEquals("Rental with ID 1 not found", exception.getMessage());
    }

    @Test
    void findByIdShouldThrowMappingException() throws SQLException {
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(12);

        Rental rental = new Rental(1, itemFromDb, renterFromDb, start, end, end, RentalStatus.ACTIVE);
        rentalRepository.save(rental);
        try (PreparedStatement statement = connection.prepareStatement("UPDATE rentals set start_time = 'error' where rental_id = ?")) {
            statement.setInt(1, 1);
            statement.executeUpdate();
        }

        MappingException exception = assertThrows(MappingException.class, () -> rentalRepository.findById(1));
        assertEquals("Failed to map rental from database", exception.getMessage());
    }

    @Test
    void shouldRejectSaveWhenNoRowsWereInserted() throws SQLException {
        String sql = """
            CREATE TEMP TRIGGER ignore_rental_insert
            BEFORE INSERT ON rentals
            BEGIN
                SELECT RAISE(IGNORE);
            END;
            """;

        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }

        Rental rental = new Rental(
                itemFromDb,
                ownerFromDb,
                LocalDateTime.now(),
                LocalDateTime.now().plusDays(1)
        );

        PersistenceException exception = assertThrows(
                PersistenceException.class,
                () -> rentalRepository.save(rental)
        );

        assertEquals("Rental was not inserted", exception.getMessage());
    }

    @Test
    void saveMethodShouldThrowPersistenceExceptionIfResultSetNextIsFalse(){
        Connection failedConnection = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    Object result = method.invoke(connection, args);

                    if (method.getName().equals("prepareStatement")) {
                        PreparedStatement preparedStatement = (PreparedStatement) result;

                        return Proxy.newProxyInstance(
                                PreparedStatement.class.getClassLoader(),
                                new Class<?>[]{PreparedStatement.class},
                                (psProxy, psMethod, psArgs) -> {
                                    Object psResult = psMethod.invoke(preparedStatement, psArgs);
                                    if (psMethod.getName().equals("getGeneratedKeys")) {
                                        ResultSet resultSet = (ResultSet) psResult;

                                        return Proxy.newProxyInstance(
                                                ResultSet.class.getClassLoader(),
                                                new Class<?>[]{ResultSet.class},
                                                (rsProxy, rsMethod, rsArgs) -> {
                                                    if (rsMethod.getName().equals("next")) {
                                                        return false;
                                                    }

                                                    return rsMethod.invoke(resultSet, rsArgs);
                                                }
                                        );
                                    }

                                    return psResult;
                                }
                        );
                    }

                    return result;
                }
        );

        RentalRepository repositoryWithException = new RentalRepositoryImpl(failedConnection);
        assertThrows(PersistenceException.class, () -> repositoryWithException.save(new Rental(itemFromDb, ownerFromDb, LocalDateTime.now(), LocalDateTime.now().plusDays(1))));
    }

    @Test
    void findByIdReturnsRentalWithIfReturnedAtIsNull() {
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(12);

        Rental rental = new Rental(1, itemFromDb, renterFromDb, start, end, null, RentalStatus.ACTIVE);
        rentalRepository.save(rental);
        Rental rentalFromDb = rentalRepository.findById(1).orElseThrow();
        assertEquals(itemFromDb.getName(), rentalFromDb.getItem().getName());
        assertNull(rentalFromDb.getReturnedAt());
    }

    @Test
    void findByIdReturnsRentalWithIfReturnedAtIsNotNull() {
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(12);

        Rental rental = new Rental(itemFromDb, renterFromDb, start, end);
        rentalRepository.save(rental);
        Rental rentalFromDb = rentalRepository.findById(1).orElseThrow();
        rentalFromDb.setReturnedAt(end);
        rentalRepository.update(rentalFromDb);
        rentalFromDb = rentalRepository.findById(1).orElseThrow();
        assertEquals(itemFromDb.getName(), rentalFromDb.getItem().getName());
        assertEquals(end.format(FORMATTER), rentalFromDb.getReturnedAt().format(FORMATTER));
    }

    @Test
    void findByStatusShouldThrowMappingException() throws SQLException {
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(12);

        Rental rental = new Rental(1, itemFromDb, renterFromDb, start, end, end, RentalStatus.ACTIVE);
        rentalRepository.save(rental);
        try (PreparedStatement statement = connection.prepareStatement("UPDATE rentals set start_time = 'error' where rental_id = ?")) {
            statement.setInt(1, 1);
            statement.executeUpdate();
        }

        MappingException exception = assertThrows(MappingException.class, () -> rentalRepository.findByStatus(RentalStatus.ACTIVE));
        assertEquals("Failed to map rental from database", exception.getMessage());
    }
}
