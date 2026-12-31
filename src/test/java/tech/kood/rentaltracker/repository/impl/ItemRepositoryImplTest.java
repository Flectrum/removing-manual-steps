package tech.kood.rentaltracker.repository.impl;

import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import tech.kood.rentaltracker.TestUsers;
import tech.kood.rentaltracker.enums.ItemStatus;
import tech.kood.rentaltracker.exception.EntityNotFoundException;
import tech.kood.rentaltracker.exception.MappingException;
import tech.kood.rentaltracker.exception.PersistenceException;
import tech.kood.rentaltracker.infrastructure.AppLogger;
import tech.kood.rentaltracker.infrastructure.DatabaseConnection;
import tech.kood.rentaltracker.model.Item;
import tech.kood.rentaltracker.model.User;
import tech.kood.rentaltracker.repository.ItemRepository;
import tech.kood.rentaltracker.repository.UserRepository;

public class ItemRepositoryImplTest {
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
    void findAllByOwnerShouldReturnOnlyItemsForOwnerId() {
        Item item2 = new Item(ownerFromDb, "item2", "description2", 10);
        item2.setStatus(ItemStatus.AVAILABLE);
        Item itemNotForOwner = new Item(renterFromDb, "item3", "description3", 15);
        itemNotForOwner.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item2);
        itemRepository.save(itemNotForOwner);
        List<Item> itemsForOwner = itemRepository.findAllByOwnerId(ownerFromDb.getId());
        assertEquals(2, itemsForOwner.size());
        for (Item item : itemsForOwner) {
            assertEquals(ownerFromDb.getId(), item.getOwner().getId());
        }
    }

    @Test
    void findByStatusShouldReturnOnlyItemsWithGivenStatus() {
        Item item2 = new Item(ownerFromDb, "item2", "description2", 10);
        item2.setStatus(ItemStatus.RENTED);
        itemRepository.save(item2);
        List<Item> availableItems = itemRepository.findByStatus(ItemStatus.AVAILABLE);
        assertEquals(1, availableItems.size());
        assertEquals(ItemStatus.AVAILABLE, availableItems.get(0).getStatus());
        assertEquals(itemFromDb.getId(), availableItems.get(0).getId());
    }

    @Test
    void saveMethodShouldThrowExceptionWhenDBFails() {
        databaseConnection.close();
        Item item = new Item(ownerFromDb, "item", "description", 5);
        item.setStatus(ItemStatus.AVAILABLE);
        assertThrows(PersistenceException.class, () -> itemRepository.save(item));
    }

    @Test
    void updateMethodShouldThrowExceptionWhenDBFails() {
        databaseConnection.close();
        assertThrows(PersistenceException.class, () -> itemRepository.update(itemFromDb));
    }

    @Test
    void findByIdMethodShouldThrowExceptionWhenDBFails() {
        databaseConnection.close();
        assertThrows(PersistenceException.class, () -> itemRepository.findById(1));
    }

    @Test
    void findAllByOwnerIdMethodShouldThrowExceptionWhenDBFails() {
        databaseConnection.close();
        assertThrows(PersistenceException.class, () -> itemRepository.findAllByOwnerId(ownerFromDb.getId()));
    }

    @Test
    void findByStatusMethodShouldThrowExceptionWhenDBFails() {
        databaseConnection.close();
        assertThrows(PersistenceException.class, () -> itemRepository.findByStatus(ItemStatus.AVAILABLE));
    }

    @Test
    void findAllByStatusAndOwnerIdNotShouldThrowExceptionWhenDBFails() {
        databaseConnection.close();
        assertThrows(PersistenceException.class,
                () -> itemRepository.findAllByStatusAndOwnerIdNot(ItemStatus.AVAILABLE, ownerFromDb.getId()));
    }

    @Test
    void saveShouldThrowWhenNameIsNull() {
        Item item = new Item(ownerFromDb, null, "description", 5);
        item.setStatus(ItemStatus.AVAILABLE);
        RuntimeException e = assertThrows(RuntimeException.class, () -> itemRepository.save(item));
        assertTrue(e.getCause().getMessage().contains("NOT NULL"));
    }

    @Test
    void itemWithInvalidStatusThrowsException() {
        SQLException e = assertThrows(SQLException.class, () -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO listed_items (owner_id, item_name, description, cost_per_day, status) "
                            + "VALUES (?, 'item', 'description', 5, 'invalid_status')")) {
                statement.setInt(1, ownerFromDb.getId());
                statement.executeUpdate();
            }
        });
        assertTrue(e.getMessage().contains("CHECK"));
    }


    @Test
    void saveMethodShouldThrowPersistenceExceptionIfResultSetNextIsFalse() {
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
        ItemRepository failedItemRepository = new ItemRepositoryImpl(failedConnection);
        Item item = new Item(ownerFromDb,"test", "test", 2);
        item.setStatus(ItemStatus.AVAILABLE);
        assertThrows(PersistenceException.class, () -> failedItemRepository.save(item));
    }

    @Test
    void updateShouldThrowEntityNotFoundExceptionWithNotSavedItem() {
        Item item = new Item(14, ownerFromDb, "Name", "Description", 12, ItemStatus.AVAILABLE, LocalDateTime.now());
        assertThrows(EntityNotFoundException.class, () -> itemRepository.update(item));
    }

    @Test
    void shouldRejectSaveWhenNoRowsWereInserted() throws SQLException {
        String sql = """
            CREATE TEMP TRIGGER ignore_item_insert
            BEFORE INSERT ON listed_items
            BEGIN
                SELECT RAISE(IGNORE);
            END;
            """;

        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }

        Item item = new Item(ownerFromDb, "test", "test", 2);
        item.setStatus(ItemStatus.AVAILABLE);
        PersistenceException exception = assertThrows(
                PersistenceException.class,
                () -> itemRepository.save(item)
        );

        assertEquals("Item was not inserted", exception.getMessage());
    }

    @Test
    void findByIdShouldThrowMappingExceptionWhenCreatedAtIsNull() throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE listed_items SET created_at = NULL WHERE item_id = ?")) {
            statement.setInt(1, itemFromDb.getId());
            statement.executeUpdate();
        }

        assertThrows(MappingException.class,
                () -> itemRepository.findById(itemFromDb.getId()));
    }

}
