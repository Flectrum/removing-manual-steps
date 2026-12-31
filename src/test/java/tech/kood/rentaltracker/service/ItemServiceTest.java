package tech.kood.rentaltracker.service;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.time.LocalDateTime;
import tech.kood.rentaltracker.TestUsers;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import tech.kood.rentaltracker.enums.ItemStatus;
import tech.kood.rentaltracker.exception.EntityNotFoundException;
import tech.kood.rentaltracker.exception.ValidationException;
import tech.kood.rentaltracker.infrastructure.AppLogger;
import tech.kood.rentaltracker.infrastructure.DatabaseConnection;
import tech.kood.rentaltracker.model.Item;
import tech.kood.rentaltracker.model.User;
import tech.kood.rentaltracker.repository.ItemRepository;
import tech.kood.rentaltracker.repository.UserRepository;
import tech.kood.rentaltracker.repository.impl.ItemRepositoryImpl;
import tech.kood.rentaltracker.repository.impl.RentalRepositoryImpl;
import tech.kood.rentaltracker.repository.impl.UserRepositoryImpl;
import tech.kood.rentaltracker.repository.RentalRepository;
import tech.kood.rentaltracker.model.Rental;

public class ItemServiceTest {
    private ItemService itemService;
    private RentalRepository rentalRepository;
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
        rentalRepository = new RentalRepositoryImpl(connection);
        User owner = new User("Owner", TestUsers.PASSWORD_HASH);
        ownerFromDb = userRepository.save(owner);
        User renter = new User("Renter", TestUsers.PASSWORD_HASH);
        renterFromDb = userRepository.save(renter);
        itemService = new ItemService(itemRepository, rentalRepository);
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
    void listItemMakesItemAvailable() throws SQLException {
        itemService.listItem(ownerFromDb, "item2", "description2", 10);
        String status = statusInDatabase(2);
        assertEquals("available", status);
    }

    @Test
    void listItemThrowValidationExceptionIfNameIsEmpty(){
        ValidationException exception = assertThrows(ValidationException.class,
                ()-> itemService.listItem(ownerFromDb, "", "Description", 2));
        assertEquals("Item name cannot be empty.", exception.getMessage());
    }

    @Test
    void listItemThrowValidationExceptionIfNameIsWhiteSpaces(){
        ValidationException exception = assertThrows(ValidationException.class,
                ()-> itemService.listItem(ownerFromDb, "   ", "Description", 2));
        assertEquals("Item name cannot be empty.", exception.getMessage());
    }

    @Test
    void listItemThrowValidationExceptionIfCostPerDayIsNegative(){
        ValidationException exception = assertThrows(ValidationException.class,
                ()-> itemService.listItem(ownerFromDb, "Item", "Description", -2));
        assertEquals("Cost per day cannot be negative. Please enter a valid amount.", exception.getMessage());
    }

    @Test
    void listItemThrowValidationExceptionIfNameIsNull(){
        ValidationException exception = assertThrows(ValidationException.class,
                ()-> itemService.listItem(ownerFromDb, null, "Description", -2));
        assertEquals("Item name cannot be empty.", exception.getMessage());
    }

    @Test
    void delistItemMakesItemUnlisted() throws SQLException {
        itemService.delist(ownerFromDb,1);
        String status = statusInDatabase(1);
        assertEquals("unlisted", status);
    }

    @Test
    void relistItemMakesItemAvailable() throws SQLException {
        itemService.delist(ownerFromDb,1);
        itemService.relist(ownerFromDb,1);
        String status = statusInDatabase(1);
        assertEquals("available", status);
    }

    @Test
    void relistShouldThrowValidationExceptionIfOwnerValidationFails(){
        User user = new User("NewUser", TestUsers.PASSWORD_HASH);
        User userFromDb = userRepository.save(user);
        ValidationException exception = assertThrows(ValidationException.class, ()->
                itemService.relist(userFromDb, 1));
        assertEquals("You are not the owner of this item.", exception.getMessage());
    }


    @Test
    void delistShouldThrowValidationExceptionIfOwnerValidationFails(){
        User user = new User("NewUser", TestUsers.PASSWORD_HASH);
        User userFromDb = userRepository.save(user);
        ValidationException exception = assertThrows(ValidationException.class, ()->
                itemService.delist(userFromDb, 1));
        assertEquals("You are not the owner of this item.", exception.getMessage());
    }

    @Test
    void delistThrowsExceptionIfAlreadyDelisted() throws SQLException {
        itemService.delist(ownerFromDb,1);
        ValidationException exception = assertThrows(ValidationException.class, () -> {
            itemService.delist(ownerFromDb,1);
        });
        assertEquals("Item is already unlisted", exception.getMessage());
        assertEquals("unlisted", statusInDatabase(1));
    }

    @Test
    void relistThrowsExceptionIfAlreadyRelisted() throws SQLException {
        ValidationException exception = assertThrows(ValidationException.class, () -> {
            itemService.relist(ownerFromDb,1);
        });
        assertEquals("Item is already available", exception.getMessage());
        assertEquals("available", statusInDatabase(1));
    }

    @Test
    void relistWithActiveRentalThrowsException() throws SQLException {
        rentalRepository.save(new Rental(itemFromDb, renterFromDb, LocalDateTime.now(),
                LocalDateTime.now().plusDays(1)));
        itemFromDb.setStatus(ItemStatus.UNLISTED);
        itemRepository.update(itemFromDb);
        ValidationException exception = assertThrows(ValidationException.class, () -> {
            itemService.relist(ownerFromDb,1);
        });
        assertEquals("Item has an active rental and cannot be relisted", exception.getMessage());
        assertEquals("unlisted", statusInDatabase(1));
    }

    @Test
    void getItemThrowsWhenNotFound() {
        EntityNotFoundException exception = assertThrows(EntityNotFoundException.class, () -> {
            itemService.getItem(999);
        });
        assertEquals("Item not found", exception.getMessage());
    }

    @Test
    void getInventoryReturnsAllItemsForOwner() {
        Item item2 = new Item(ownerFromDb, "item2", "description2", 10);
        item2.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item2);
        List<Item> items = itemService.getInventory(ownerFromDb);
        assertEquals(2, items.get(0).getId());
        assertEquals(itemFromDb.getId(), items.get(1).getId());
    }

    @Test
    void findAllAvailableItemsReturnsOnlyAvailableItems() throws SQLException {
        Item item2 = new Item(ownerFromDb, "item2", "description2", 10);
        item2.setStatus(ItemStatus.UNLISTED);
        itemRepository.save(item2);
        User user = new User("User2", TestUsers.PASSWORD_HASH);
        userRepository.save(user);
        List<Item> availableItems = itemService.getListings(user);
        assertEquals(1, availableItems.size());
        assertEquals(itemFromDb.getId(), availableItems.get(0).getId());
    }

    private String statusInDatabase(int itemId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT status FROM listed_items WHERE item_id = ?")) {
            statement.setInt(1, itemId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return resultSet.getString("status");
                } else {
                    throw new EntityNotFoundException("Item not found in database");
                }
            }
        }
    }
}
