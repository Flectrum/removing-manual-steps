package tech.kood.rentaltracker;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tech.kood.rentaltracker.enums.ItemStatus;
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
import tech.kood.rentaltracker.service.UserService;


import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MenuTest {

    private final InputStream originalIn = System.in;
    private final PrintStream originalOut = System.out;
    private DatabaseConnection databaseConnection;
    @TempDir
    Path tempDir;
    UserRepository userRepository;
    UserService userService;
    ItemRepository itemRepository;
    RentalRepository rentalRepository;
    Menu menu;

    @BeforeEach
    void setUp() {
        String temp = tempDir.resolve("test.db").toString();
        AppLogger.setLogFile(tempDir.resolve("test.log"));
        databaseConnection = new DatabaseConnection("jdbc:sqlite:" + temp);
        databaseConnection.connect();
        databaseConnection.initializeDatabase();
        userRepository = new UserRepositoryImpl(databaseConnection.getConnection());
        itemRepository = new ItemRepositoryImpl(databaseConnection.getConnection());
        rentalRepository = new RentalRepositoryImpl(databaseConnection.getConnection());
        userService = new UserService(userRepository);
    }

    @AfterEach
    void clean() {
        databaseConnection.close();
        AppLogger.setLogFile(Path.of("app.log"));
        System.setIn(originalIn);
        System.setOut(originalOut);
    }

    @Test
    void userRegisteredSuccessfully() {

        String input = "2\nBob\ntest\n5";
        String actualOutput = getOutput(input);
        assertTrue(actualOutput.contains("Registered successfully"));
    }


    @Test
    void userRegisteredShouldDisplayErrorMessageIfUserExist() {
        userService.register("Bob", "pass");
        String input = "2\nBob\ntest\n2\nMaria\ntest\n5";
        String actualOutput = getOutput(input);
        assertTrue(actualOutput.contains("Username already exists"));
    }

    @Test
    void userLoginSuccessfully() {
        userService.register("Bob", "test");
        String input = "1\nBob\ntest\n5";
        String actualOutput = getOutput(input);
        assertTrue(actualOutput.contains("Logged in successfully"));
    }

    @Test
    void userLoginShouldDisplayErrorMessageIfUserNotExist() {
        userService.register("Bob", "test");
        String input = "1\nMaria\ntest\n1\nBob\ntest\n5";
        String actualOutput = getOutput(input);
        assertTrue(actualOutput.contains("Invalid username or password"));
        assertTrue(actualOutput.contains("Logged in successfully"));
    }

    @Test
    void userLoginShouldDisplayErrorMessageIfUserEntersInvalidPassword() {
        userService.register("Bob", "test");
        String input = "1\nBob\npassword\n1\nBob\ntest\n5";
        String actualOutput = getOutput(input);
        assertTrue(actualOutput.contains("Invalid username or password"));
        assertTrue(actualOutput.contains("Logged in successfully"));
    }

    @Test
    void authenticateUserShouldDisplayInvalidOption(){
        String input = "5\n2\nBob\npassword\n5";
        String actualOutput = getOutput(input);
        assertTrue(actualOutput.contains("Invalid option. Use 1, 2"));
    }

    @Test
    void authenticateUserShouldDisplayInvalidInput(){
        String input = "test\n2\nBob\npassword\n5";
        String actualOutput = getOutput(input);
        assertTrue(actualOutput.contains("Invalid input. Please enter a number"));
    }

    @Test
    void displayMenuShouldExitWhenUserSelectsFive() {
        userService.register("Bob", "test");
        assertTrue(userRepository.existsByUsername("Bob"));
        String input = "1\nBob\ntest\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("5) Exit"));
        assertEquals(2, actualOutput.split("=== Rental tracker ===", -1).length - 1);
    }

    @Test
    void displayMenuShouldContinueWhenUserEntersNonNumericInput() {
        userService.register("Bob", "test");
        assertTrue(userRepository.existsByUsername("Bob"));
        String input = "1\nBob\ntest\nsomething\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("Invalid input. Please enter a number."));
        assertEquals(3, actualOutput.split("=== Rental tracker ===", -1).length - 1);
    }

    @Test
    void displayMenuShouldShowInvalidOptionWhenUserEntersNumberOutsideRange() {
        userService.register("Bob", "test");
        assertTrue(userRepository.existsByUsername("Bob"));
        String input = "1\nBob\ntest\n9\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("Invalid option. Use 1, 2, 3, 4, or 5."));
        assertEquals(3, actualOutput.split("=== Rental tracker ===", -1).length - 1);
    }


    @Test
    void displayMenuShouldOpenListAnItemWhenUserSelectsOne() {
        userService.register("Bob", "test");
        String input = "1\nBob\ntest\n1\nHammer\nGood hammer\n12\n5";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("Enter item description:"));
        assertTrue(actualOutput.contains("Enter cost per day:"));
        assertTrue(actualOutput.contains("Item listed successfully."));

    }

    @Test
    void displayMenuShouldOpenBrowseListingsWithEmptyListWhenUserSelectsThree() {
        userService.register("Bob", "test");
        String input = "1\nBob\ntest\n3\n1\n5";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== Listings === "));
        assertTrue(actualOutput.contains("There are no available items at the moment"));

    }

    @Test
    void displayMenuShouldOpenConfirmAReturnWithEmptyListWhenUserSelectsFour() {
        userService.register("Bob", "test");
        String input = "1\nBob\ntest\n4\n1\n5";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== Confirm a return ==="));
        assertTrue(actualOutput.contains("There are no active rentals at the moment"));

    }

    @Test
    void listAnItemShouldAskAgainIfNameIsEmpty() {
        userService.register("Bob", "test");
        String input = "1\nBob\ntest\n1\n   \nHammer\nGood hammer\n12\n5";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("Item name cannot be empty. Please enter a valid name."));
        assertTrue(actualOutput.contains("Enter item description:"));
        assertTrue(actualOutput.contains("Enter cost per day:"));
        assertTrue(actualOutput.contains("Item listed successfully."));

    }

    @Test
    void listAnItemShouldDisplayErrorMessage() throws SQLException {
        userService.register("Bob", "test");
        Connection connection = databaseConnection.getConnection();
        try (Statement statement = connection.createStatement()) {
            statement.execute("DROP TABLE listed_items");
        }

        String actualOutput = getOutput("1\nBob\ntest\n1\ntestName\ntestDescription\n12\n5\n");

        assertTrue(actualOutput.contains("Error:"));
    }

    @Test
    void listAnItemShouldDisplayErrorMessageIfCostIsNegative() {
        userService.register("Bob", "test");
        String input = "1\nBob\ntest\n1\nHammer\nGood hammer\n-12\n5";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("Enter item description:"));
        assertTrue(actualOutput.contains("Enter cost per day:"));
        assertTrue(actualOutput.contains("Cost per day cannot be negative. Please enter a valid amount."));


    }

    @Test
    void viewMyInventoryShouldDisplayNextPageOptionWhenItemListIsMoreThanFive() {
        User ownerFromDb = userService.register("Bob", "test");
        for (int i = 0; i < 6; i++) {
            Item item = new Item(ownerFromDb, "Item" + i, "Description", 10);
            item.setStatus(ItemStatus.AVAILABLE);
            itemRepository.save(item);
        }
        String input = "1\nBob\ntest\n2\n7\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("Next page"));
    }

    @Test
    void viewMyInventoryShouldStayOnLastPageWhenInvalidOptionSelected() {
        User owner = userService.register("Bob", "test");
        for (int i = 1; i <= 11; i++) {
            Item item = new Item(owner, "Item" + i, "Description", 10);
            item.setStatus(ItemStatus.AVAILABLE);
            itemRepository.save(item);
        }

        String input = "1\nBob\ntest\n2\n6\n7\n4\n3\n5\n";

        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("Previous page"));
        assertTrue(actualOutput.contains("Unknown command"));
        assertTrue(actualOutput.contains("Item11"));
    }

    @Test
    void viewMyInventoryShouldDisplayPreviousPageOptionWhenItemListIsMoreThanFiveAndPageIsNumberTwo() {
        User owner = userService.register("Bob", "test");
        for (int i = 0; i < 6; i++) {
            Item item = new Item(owner, "Item" + i, "Description", 10);
            item.setStatus(ItemStatus.AVAILABLE);
            itemRepository.save(item);
        }
        String input = "1\nBob\ntest\n2\n6\n3\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("Previous page"));
    }

    @Test
    void viewMyInventoryShouldNavigateFromPageTwoToPageOne() {
        User owner = userService.register("Bob", "test");
        for (int i = 0; i < 10; i++) {
            Item item = new Item(owner, "Item" + i, "Description", 10);
            item.setStatus(ItemStatus.AVAILABLE);
            itemRepository.save(item);
        }
        String input = "1\nBob\ntest\n2\n6\n6\n7\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("Next page"));
        assertTrue(actualOutput.contains("Previous page"));
    }

    @Test
    void viewMyInventoryShouldStayOnCurrentPageIfItemSelectedOnSecondPage() {
        User owner = userService.register("Bob", "test");
        for (int i = 0; i < 11; i++) {
            Item item = new Item(owner, "Item" + i, "Description", 10);
            item.setStatus(ItemStatus.AVAILABLE);
            itemRepository.save(item);
        }

        String input = "1\nBob\ntest\n2\n6\n6\n7\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("Next page"));
        assertTrue(actualOutput.contains("Previous page"));
        assertTrue(actualOutput.contains("Item6"));
        assertTrue(actualOutput.contains("Item7"));
        assertTrue(actualOutput.contains("Item8"));
        assertTrue(actualOutput.contains("Item9"));
        assertTrue(actualOutput.contains("Item10"));
    }

    @Test
    void listAnItemShouldDisplayValidInputMessageIfCostIsNotANumber() {
        userService.register("Bob", "test");
        String input = "1\nBob\ntest\n1\nHammer\nGood hammer\ncost\n5";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("Enter item description:"));
        assertTrue(actualOutput.contains("Enter cost per day:"));
        assertTrue(actualOutput.contains("Invalid input. Please enter a valid number for cost per day."));


    }

    @Test
    void listAnItemShouldAskToKeepDescriptionEmptyWithEmptyInputAndY() {
        userService.register("Bob", "test");
        String input = "1\nBob\ntest\n1\nHammer\n  \ny\n12\n5";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("Item description is empty. You sure you want to continue? (Y/N)"));
        assertTrue(actualOutput.contains("Enter item description:"));
        assertTrue(actualOutput.contains("Enter cost per day:"));
        assertTrue(actualOutput.contains("Item listed successfully."));

    }


    @Test
    void listAnItemShouldAskDescriptionAgainWithEmptyInputAndN() {
        userService.register("Bob", "test");
        String input = "1\nBob\ntest\n1\nHammer\n  \nn\ndescription\n12\n5";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("Item description is empty. You sure you want to continue? (Y/N)"));
        assertTrue(actualOutput.contains("Enter item description:"));
        assertTrue(actualOutput.contains("Enter cost per day:"));
        assertTrue(actualOutput.contains("Item listed successfully."));
        assertEquals(2, actualOutput.split("Enter item description:", -1).length - 1);
    }

    @Test
    void listAnItemShouldKeepDescriptionEmptyWithEmptyInput() {
        userService.register("Bob", "test");
        String input = "1\nBob\ntest\n1\nHammer\n  \n \ndescription\n12\n5";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("Item description is empty. You sure you want to continue? (Y/N)"));
        assertTrue(actualOutput.contains("Enter item description:"));
        assertTrue(actualOutput.contains("Enter cost per day:"));
        assertTrue(actualOutput.contains("Item listed successfully."));
        assertEquals(2, actualOutput.split("Enter item description:", -1).length - 1);
    }

    @Test
    void displayMenuShouldOpenViewMyInventoryWhenUserSelectsTwo() {
        User owner = userService.register("Bob", "test");
        Item item = new Item(owner, "Item", "Description", 2);
        item.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item);
        String input = "1\nBob\ntest\n2\n2\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== MY INVENTORY ==="));
        assertTrue(actualOutput.contains("Item available"));

    }

    @Test
    void displayMenuShouldOpenViewMyInventoryWithoutItemsWhenUserSelectsTwo() {
        userService.register("Bob", "test");
        String input = "1\nBob\ntest\n2\n1\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== MY INVENTORY ==="));
        assertTrue(actualOutput.contains("You have no items listed."));

    }


    @Test
    void viewMyInventoryShouldOpenItemDetails() {
        User owner = userService.register("Bob", "test");
        Item item = new Item(owner, "Hammer", "Good Hammer", 2);
        item.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item);
        String input = "1\nBob\ntest\n2\n1\n2\n2\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== MY INVENTORY ==="));
        assertTrue(actualOutput.contains("Good Hammer"));

    }

    @Test
    void viewMyInventoryShouldDelistItemIfItemAvailable() {
        User owner = userService.register("Bob", "test");
        Item item = new Item(owner, "Hammer", "Good Hammer", 2);
        item.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item);
        String input = "1\nBob\ntest\n2\n1\n1\n2\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== MY INVENTORY ==="));
        assertTrue(actualOutput.contains("1) Delist item"));
        assertTrue(actualOutput.contains("Item delisted successfully"));
        assertEquals(ItemStatus.UNLISTED, itemRepository.findAllByOwnerId(owner.getId()).getFirst().getStatus());

    }

    @Test
    void viewMyInventoryShouldDelistItemIfItemRented() {
        User owner = userService.register("Bob", "test");
        Item item = new Item(owner, "Hammer", "Good Hammer", 2);
        item.setStatus(ItemStatus.RENTED);
        itemRepository.save(item);
        String input = "1\nBob\ntest\n2\n1\n1\n2\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== MY INVENTORY ==="));
        assertTrue(actualOutput.contains("1) Delist item"));
        assertTrue(actualOutput.contains("Item delisted successfully"));
        assertEquals(ItemStatus.UNLISTED, itemRepository.findAllByOwnerId(owner.getId()).getFirst().getStatus());
    }


    @Test
    void viewMyInventoryShouldRelistItemIfItemUnlisted() {
        User owner = userService.register("Bob", "test");
        Item item = new Item(owner, "Hammer", "Good Hammer", 2);
        item.setStatus(ItemStatus.UNLISTED);
        itemRepository.save(item);
        String input = "1\nBob\ntest\n2\n1\n1\n2\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== MY INVENTORY ==="));
        assertTrue(actualOutput.contains("1) Relist item"));
        assertTrue(actualOutput.contains("Item relisted successfully"));
        assertEquals(ItemStatus.AVAILABLE, itemRepository.findAllByOwnerId(owner.getId()).getFirst().getStatus());
    }


    @Test
    void viewMyInventoryShouldDisplayUnknownCommandIfInputIsMoreThanRange() {
        User owner = userService.register("Bob", "test");
        Item item = new Item(owner, "Hammer", "Good Hammer", 2);
        item.setStatus(ItemStatus.UNLISTED);
        itemRepository.save(item);
        String input = "1\nBob\ntest\n2\n10\n2\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== MY INVENTORY ==="));
        assertTrue(actualOutput.contains("Unknown command"));


    }

    @Test
    void viewMyInventoryShouldDisplayUnknownCommandIfInputIsLessThanRange() {
        User owner = userService.register("Bob", "test");
        Item item = new Item(owner, "Hammer", "Good Hammer", 2);
        item.setStatus(ItemStatus.UNLISTED);
        itemRepository.save(item);
        String input = "1\nBob\ntest\n2\n0\n2\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== MY INVENTORY ==="));
        assertTrue(actualOutput.contains("Unknown command"));


    }

    @Test
    void viewMyInventoryShouldDisplayErrorMessage() throws SQLException {
        userService.register("Bob", "test");
        Connection connection = databaseConnection.getConnection();
        try (Statement statement = connection.createStatement()) {
            statement.execute("DROP TABLE listed_items");
        }

        String actualOutput = getOutput("1\nBob\ntest\n2\n5\n");

        assertTrue(actualOutput.contains("Error:"));
    }

    @Test
    void viewMyInventoryShouldSelectItemOnSecondPageWhenBothNavigationOptionsAreAvailable() {
        User owner = userService.register("Bob", "test");
        for (int i = 1; i <= 11; i++) {
            Item item = new Item(owner, "Item" + i, "Description", 10);
            item.setStatus(ItemStatus.AVAILABLE);
            itemRepository.save(item);
        }

        String input = "1\nBob\ntest\n2\n6\n1\n2\n8\n5\n";

        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("Item6"));
        assertTrue(actualOutput.contains("Previous page"));
        assertTrue(actualOutput.contains("Next page"));
    }

    @Test
    void viewMyInventoryShouldDisplayUnknownCommandIfInputIsOutOfRangeInItemDetails() {
        User owner = userService.register("Bob", "test");
        Item item = new Item(owner, "Hammer", "Good Hammer", 2);
        item.setStatus(ItemStatus.UNLISTED);
        itemRepository.save(item);
        String input = "1\nBob\ntest\n2\n1\n10\n2\n2\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== MY INVENTORY ==="));
        assertTrue(actualOutput.contains("Unknown command"));
    }

    @Test
    void viewMyInventoryShouldDisplayInvalidInputInItemDetails() {
        User owner = userService.register("Bob", "test");
        Item item = new Item(owner, "Hammer", "Good Hammer", 2);
        item.setStatus(ItemStatus.UNLISTED);
        itemRepository.save(item);
        String input = "1\nBob\ntest\n2\n1\ntest\n2\n2\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== MY INVENTORY ==="));
        assertTrue(actualOutput.contains("Invalid input. Please enter a number"));
    }

    @Test
    void viewMyInventoryShouldDisplayInvalidInputIfInputIsNotANumber() {
        User owner = userService.register("Bob", "test");
        Item item = new Item(owner, "Hammer", "Good Hammer", 2);
        item.setStatus(ItemStatus.UNLISTED);
        itemRepository.save(item);
        String input = "1\nBob\ntest\n2\ntext\n2\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== MY INVENTORY ==="));
        assertTrue(actualOutput.contains("Invalid input. Please enter a number"));
    }

    @Test
    void viewMyInventoryShouldNavigateFromPageThreeToPageTwo() {
        User owner = userService.register("Bob", "test");

        for (int i = 1; i <= 11; i++) {
            Item item = new Item(owner, "Item" + i, "Description", 10);
            item.setStatus(ItemStatus.AVAILABLE);
            itemRepository.save(item);
        }

        String input = "1\nBob\ntest\n2\n6\n7\n2\n8\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("Previous page"));
        assertTrue(actualOutput.contains("Item6"));
        assertTrue(actualOutput.contains("Item10"));
    }


    @Test
    void recordARentalShouldDisplayAllAvailableItems() {
        User owner = userService.register("Bob", "test");
        Item item = new Item(owner, "Hammer", "Good Hammer", 2);
        item.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item);
        String input = "2\nMaria\ntest\n3\n2\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== Listings ==="));
        assertTrue(actualOutput.contains("Hammer 2/day"));
    }

    @Test
    void recordARentalShouldDisplayInvalidInputIfInputIsNotANumber() {
        User owner = userService.register("Bob", "test");
        Item item = new Item(owner, "Hammer", "Good Hammer", 2);
        item.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item);
        String input = "2\nMaria\ntest\n3\ninvalid\n2\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== Listings ==="));
        assertTrue(actualOutput.contains("Invalid input. Please enter a number"));
    }

    @Test
    void recordARentalShouldDisplayUnknownCommandIfInputIsLessThanRange() {
        User owner = userService.register("Bob", "test");
        Item item = new Item(owner, "Hammer", "Good Hammer", 2);
        item.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item);
        String input = "2\nMaria\ntest\n3\n0\n2\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== Listings ==="));
        assertTrue(actualOutput.contains("Unknown command"));
    }


    @Test
    void recordARentalShouldDisplayUnknownCommandIfInputIsMoreThanRange() {
        User owner = userService.register("Bob", "test");
        Item item = new Item(owner, "Hammer", "Good Hammer", 2);
        item.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item);
        String input = "2\nMaria\ntest\n3\n20\n2\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== Listings ==="));
        assertTrue(actualOutput.contains("Unknown command"));
    }

    @Test
    void recordARentalShouldDisplayItemDetails() {
        User owner = userService.register("Bob", "test");
        Item item = new Item(owner, "Hammer", "Good Hammer", 2);
        item.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item);
        String input = "2\nMaria\ntest\n3\n1\n2\n2\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== Listings ==="));
        assertTrue(actualOutput.contains("=== Hammer ==="));
    }

    @Test
    void recordARentalShouldDisplayUnknownCommandInItemDetails() {
        User owner = userService.register("Bob", "test");
        Item item = new Item(owner, "Hammer", "Good Hammer", 2);
        item.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item);
        String input = "2\nMaria\ntest\n3\n1\n10\n2\n2\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== Listings ==="));
        assertTrue(actualOutput.contains("=== Hammer ==="));
        assertTrue(actualOutput.contains("Unknown command"));

    }

    @Test
    void recordARentalShouldDisplayInvalidInputInItemDetails() {
        User owner = userService.register("Bob", "test");
        Item item = new Item(owner, "Hammer", "Good Hammer", 2);
        item.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item);
        String input = "2\nMaria\ntest\n3\n1\ntest\n2\n2\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== Listings ==="));
        assertTrue(actualOutput.contains("=== Hammer ==="));
        assertTrue(actualOutput.contains("Invalid input. Please enter a number"));

    }

    @Test
    void recordARentalShouldDisplayInvalidInputIfDurationIsNotAnInt() {
        User owner = userService.register("Bob", "test");
        Item item = new Item(owner, "Hammer", "Good Hammer", 2);
        item.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item);
        String input = "2\nMaria\ntest\n3\n1\n1\nDaniil\ntest\n20\n1\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== Listings ==="));
        assertTrue(actualOutput.contains("=== Hammer ==="));
        assertTrue(actualOutput.contains("Invalid input. Please enter a number"));
        assertTrue(actualOutput.contains("Item successfully rented"));


    }

    @Test
    void recordARentalShouldSaveRental() {
        User owner = userService.register("Bob", "test");
        Item item = new Item(owner, "Hammer", "Good Hammer", 2);
        item.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item);
        String input = "2\nMaria\ntest\n3\n1\n1\nMaria\n23\n1\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== Listings ==="));
        assertTrue(actualOutput.contains("Enter duration of days:"));
        assertTrue(actualOutput.contains("Item successfully rented"));


    }

    @Test
    void recordARentalShouldDisplayNextAndPreviousPages() {
        User owner = userService.register("Bob", "test");
        for (int i = 1; i <= 6; i++) {
            Item item = new Item(owner, "Item" + i, "Description", 10);
            item.setStatus(ItemStatus.AVAILABLE);
            itemRepository.save(item);
        }

        String input = "2\nMaria\ntest\n3\n6\n2\n7\n5\n";
        String actualOutput = getOutput(input);
        assertTrue(actualOutput.contains("Next page"));
        assertTrue(actualOutput.contains("Previous page"));


    }

    @Test
    void recordARentalShouldDisplayErrorMessage() {
        User owner = userService.register("Bob", "test");
        Item item = new Item(owner, "Hammer", "Good Hammer", 2);
        item.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item);
        String input = "2\nMaria\ntest\n3\n1\n1\nMaria\n-23\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== Listings ==="));
        assertTrue(actualOutput.contains("Enter duration of days:"));
        assertTrue(actualOutput.contains("Error: "));


    }


    @Test
    void confirmAReturnShouldDisplayAllActiveRentals() {
        User owner = userService.register("Bob", "test");
        User renter = userService.register("Maria", "test");
        Item item = new Item(owner, "Hammer", "Good Hammer", 2);
        item.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item);
        Item itemFromDb = itemRepository.findAllByOwnerId(owner.getId()).getFirst();
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(10);
        Rental rental = new Rental(itemFromDb, renter, start, end);
        rentalRepository.save(rental);
        String input = "1\nBob\ntest\n4\n2\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== Confirm a return ==="));
        assertTrue(actualOutput.contains("Hammer: Maria"));
    }


    @Test
    void confirmAReturnShouldDisplayNextAndPreviousPages() {
        User ownerFromDb = userService.register("Bob", "test");
        for (int i = 0; i < 6; i++) {
            Item item = new Item(ownerFromDb, "Item" + i, "Description", 10);
            item.setStatus(ItemStatus.AVAILABLE);
            itemRepository.save(item);
        }
        List<Item> items = itemRepository.findByStatus(ItemStatus.AVAILABLE);
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(1);
        User user1 = userRepository.save(new User("1", TestUsers.PASSWORD_HASH));
        User user2 = userRepository.save(new User("2", TestUsers.PASSWORD_HASH));
        User user3 = userRepository.save(new User("3", TestUsers.PASSWORD_HASH));
        User user4 = userRepository.save(new User("4", TestUsers.PASSWORD_HASH));
        User user5 = userRepository.save(new User("5", TestUsers.PASSWORD_HASH));
        User user6 = userRepository.save(new User("6", TestUsers.PASSWORD_HASH));
        Rental rental1 = new Rental(items.get(0), user1, start, end);
        Rental rental2 = new Rental(items.get(1), user2, start, end);
        Rental rental3 = new Rental(items.get(2), user3, start, end);
        Rental rental4 = new Rental(items.get(3), user4, start, end);
        Rental rental5 = new Rental(items.get(4), user5, start, end);
        Rental rental6 = new Rental(items.get(5), user6, start, end);
        rentalRepository.save(rental1);
        rentalRepository.save(rental2);
        rentalRepository.save(rental3);
        rentalRepository.save(rental4);
        rentalRepository.save(rental5);
        rentalRepository.save(rental6);

        String input = "1\nBob\ntest\n4\n1\n2\n6\n3\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("Next page"));
        assertTrue(actualOutput.contains("Item1"));
        assertTrue(actualOutput.contains("Item5"));

    }

    @Test
    void confirmAReturnShouldDisplayInvalidInputIfInputNotANumber() {
        User owner = userService.register("Bob", "test");
        User renter = userService.register("Maria", "test");
        Item item = new Item(owner, "Hammer", "Good Hammer", 2);
        item.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item);
        Item itemFromDb = itemRepository.findAllByOwnerId(owner.getId()).getFirst();
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(10);
        Rental rental = new Rental(itemFromDb, renter, start, end);
        rentalRepository.save(rental);
        String input = "1\nBob\ntest\n4\ntest\n2\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== Confirm a return ==="));
        assertTrue(actualOutput.contains("Invalid input. Please enter a number"));
    }

    @Test
    void confirmAReturnShouldDisplayUnknownCommandIfInputLessThanRange() {
        User owner = userService.register("Bob", "test");
        User renter = userService.register("Maria", "test");
        Item item = new Item(owner, "Hammer", "Good Hammer", 2);
        item.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item);
        Item itemFromDb = itemRepository.findAllByOwnerId(owner.getId()).getFirst();
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(10);
        Rental rental = new Rental(itemFromDb, renter, start, end);
        rentalRepository.save(rental);
        String input = "1\nBob\ntest\n4\n0\n2\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== Confirm a return ==="));
        assertTrue(actualOutput.contains("Unknown command"));
    }

    @Test
    void confirmAReturnShouldDisplayUnknownCommandIfInputMoreThanRange() {
        User owner = userService.register("Bob", "test");
        User renter = userService.register("Maria", "test");
        Item item = new Item(owner, "Hammer", "Good Hammer", 2);
        item.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item);
        Item itemFromDb = itemRepository.findAllByOwnerId(owner.getId()).getFirst();
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(10);
        Rental rental = new Rental(itemFromDb, renter, start, end);
        rentalRepository.save(rental);
        String input = "1\nBob\ntest\n4\n100\n2\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== Confirm a return ==="));
        assertTrue(actualOutput.contains("Unknown command"));
    }

    @Test
    void confirmAReturnShouldDisplayRentalDetails() {
        User owner = userService.register("Bob", "test");
        User renter = userService.register("Maria", "test");
        Item item = new Item(owner, "Hammer", "Good Hammer", 2);
        item.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item);
        Item itemFromDb = itemRepository.findAllByOwnerId(owner.getId()).getFirst();
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(10);
        Rental rental = new Rental(itemFromDb, renter, start, end);
        rentalRepository.save(rental);
        String input = "1\nBob\ntest\n4\n1\n2\n2\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== Confirm a return ==="));
        assertTrue(actualOutput.contains("=== Hammer ==="));
        assertTrue(actualOutput.contains("renter Maria"));
        assertTrue(actualOutput.contains("status ACTIVE"));

    }

    @Test
    void confirmAReturnShouldDisplayUnknownCommandInRentalDetails() {
        User owner = userService.register("Bob", "test");
        User renter = userService.register("Maria", "test");
        Item item = new Item(owner, "Hammer", "Good Hammer", 2);
        item.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item);
        Item itemFromDb = itemRepository.findAllByOwnerId(owner.getId()).getFirst();
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(10);
        Rental rental = new Rental(itemFromDb, renter, start, end);
        rentalRepository.save(rental);
        String input = "1\nBob\ntest\n4\n1\n12\n2\n2\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== Confirm a return ==="));
        assertTrue(actualOutput.contains("=== Hammer ==="));
        assertTrue(actualOutput.contains("renter Maria"));
        assertTrue(actualOutput.contains("status ACTIVE"));
        assertTrue(actualOutput.contains("Unknown command"));

    }

    @Test
    void confirmAReturnShouldDisplayInvalidInputInRentalDetails() {
        User owner = userService.register("Bob", "test");
        User renter = userService.register("Maria", "test");
        Item item = new Item(owner, "Hammer", "Good Hammer", 2);
        item.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item);
        Item itemFromDb = itemRepository.findAllByOwnerId(owner.getId()).getFirst();
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(10);
        Rental rental = new Rental(itemFromDb, renter, start, end);
        rentalRepository.save(rental);
        String input = "1\nBob\ntest\n4\n1\ntest\n2\n2\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== Confirm a return ==="));
        assertTrue(actualOutput.contains("=== Hammer ==="));
        assertTrue(actualOutput.contains("renter Maria"));
        assertTrue(actualOutput.contains("status ACTIVE"));
        assertTrue(actualOutput.contains("Invalid input. Please enter a number"));

    }

    @Test
    void confirmAReturnShouldDisplaySuccessMessageWhenReturnIsConfirmed() {
        User owner = userService.register("Bob", "test");
        User renter = userService.register("Maria", "test");
        Item item = new Item(owner, "Hammer", "Good Hammer", 2);
        item.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item);
        Item itemFromDb = itemRepository.findAllByOwnerId(owner.getId()).getFirst();
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(10);
        itemFromDb.setStatus(ItemStatus.RENTED);
        itemRepository.update(itemFromDb);
        Rental rental = new Rental(itemFromDb, renter, start, end);
        rentalRepository.save(rental);
        String input = "1\nBob\ntest\n4\n1\n1\n1\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== Confirm a return ==="));
        assertTrue(actualOutput.contains("=== Hammer ==="));
        assertTrue(actualOutput.contains("renter Maria"));
        assertTrue(actualOutput.contains("1) Confirm return"));
        assertTrue(actualOutput.contains("Rental returned"));

    }

    @Test
    void confirmAReturnShouldDisplayErrorMessageIfItemIsAlreadyAvailable() {
        User owner = userService.register("Bob", "test");
        ;
        User renter = userService.register("Maria", "test");
        Item item = new Item(owner, "Hammer", "Good Hammer", 2);
        item.setStatus(ItemStatus.AVAILABLE);
        itemRepository.save(item);
        Item itemFromDb = itemRepository.findAllByOwnerId(owner.getId()).getFirst();
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusDays(10);
        Rental rental = new Rental(itemFromDb, renter, start, end);
        rentalRepository.save(rental);
        String input = "1\nBob\ntest\n4\n1\n1\n5\n";
        String actualOutput = getOutput(input);

        assertTrue(actualOutput.contains("=== Confirm a return ==="));
        assertTrue(actualOutput.contains("=== Hammer ==="));
        assertTrue(actualOutput.contains("renter Maria"));
        assertTrue(actualOutput.contains("1) Confirm return"));
        assertTrue(actualOutput.contains("Error: Item status is already 'Available'"));

    }

    private String getOutput(String input) {
        InputStream in = new ByteArrayInputStream(input.getBytes());
        System.setIn(in);
        Scanner scanner = new Scanner(System.in);
        menu = new Menu(databaseConnection, scanner);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        System.setOut(new PrintStream(output));
        menu.authenticateUser();
        return output.toString();
    }


}