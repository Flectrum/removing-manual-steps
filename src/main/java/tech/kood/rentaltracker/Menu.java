package tech.kood.rentaltracker;

import tech.kood.rentaltracker.enums.ItemStatus;
import tech.kood.rentaltracker.exception.RentalTrackerException;
import tech.kood.rentaltracker.exception.ValidationException;
import tech.kood.rentaltracker.infrastructure.DatabaseConnection;
import tech.kood.rentaltracker.model.Item;
import tech.kood.rentaltracker.model.Rental;
import tech.kood.rentaltracker.model.User;
import tech.kood.rentaltracker.pagination.Pagination;
import tech.kood.rentaltracker.repository.ItemRepository;
import tech.kood.rentaltracker.repository.RentalRepository;
import tech.kood.rentaltracker.repository.UserRepository;
import tech.kood.rentaltracker.repository.impl.ItemRepositoryImpl;
import tech.kood.rentaltracker.repository.impl.RentalRepositoryImpl;
import tech.kood.rentaltracker.repository.impl.UserRepositoryImpl;
import tech.kood.rentaltracker.service.ItemService;
import tech.kood.rentaltracker.service.RentalService;
import tech.kood.rentaltracker.service.UserService;

import java.sql.Connection;
import java.util.List;
import java.util.Scanner;

import static tech.kood.rentaltracker.util.DateTimeUtils.FORMATTER;

public class Menu {
    private final Scanner scanner;
    private final RentalService rentalService;
    private final ItemService itemService;
    private final UserService userService;
    private int lastNum = 0;
    private boolean isPrev = false;
    private boolean isNext = false;
    private User currentUser;


    public Menu(DatabaseConnection databaseConnection, Scanner scanner) {
        this.scanner = scanner;
        Connection connection = databaseConnection.getConnection();
        UserRepository userRepository = new UserRepositoryImpl(connection);
        ItemRepository itemRepository = new ItemRepositoryImpl(connection);
        RentalRepository rentalRepository = new RentalRepositoryImpl(connection);
        userService = new UserService(userRepository);
        itemService = new ItemService(itemRepository, rentalRepository);
        rentalService = new RentalService(connection, rentalRepository, itemRepository);
    }


    public void authenticateUser() {
        boolean isAuthenticated = false;
        while (!isAuthenticated) {
            try {
                System.out.println("=== Rental tracker ===");
                System.out.println("Do you have an account?");
                System.out.println("1) Log in");
                System.out.println("2) Register");
                System.out.print("> ");
                int choice = getIntegerInput();
            switch (choice) {
                case 1 -> isAuthenticated = login();
                case 2 -> isAuthenticated = register();
                default -> System.out.println("Invalid option. Use 1, 2");
            }
            } catch (NumberFormatException e) {
                System.out.println("Invalid input. Please enter a number");
            }
        }
            displayMenu();
    }

    private boolean register() {
        while (true) {
            try {
                System.out.print("Enter Username: ");
                String username = scanner.nextLine();
                System.out.print("Enter password: ");
                String password = scanner.nextLine();
                currentUser = userService.register(username, password);
            } catch (ValidationException e) {
                System.out.println(e.getMessage());
                continue;
            }
            System.out.println("Registered successfully");
            break;
        }
        return true;
    }

    private boolean login () {
        while (true) {
            try {
                System.out.print("Enter Username: ");
                String username = scanner.nextLine();
                System.out.print("Enter password: ");
                String password = scanner.nextLine();
                currentUser = userService.login(username, password);
            } catch (ValidationException e) {
                System.out.println(e.getMessage());
                continue;
            }
            System.out.println("Log in successfully");
            break;
        }
        return true;
    }

    public void displayMenu() {
        boolean isRunning = true;
        while (isRunning) {
            isRunning = handleMenuSelection(isRunning);
        }
    }


    private boolean handleMenuSelection(boolean isRunning) {
        printMainMenu();

        int userResponse;
        try {
            System.out.print("Please select an option (1-5): ");
            userResponse = getIntegerInput();
        } catch (NumberFormatException e) {
            System.out.println("Invalid input. Please enter a number.");
            return isRunning;
        }
        isRunning = switchMenuSection(isRunning, userResponse);
        return isRunning;
    }


    private boolean switchMenuSection(boolean isRunning, int userResponse) {
        switch (userResponse) {
            case 1 -> listAnItem();
            case 2 -> viewMyInventory();
            case 3 -> browseListings();
            case 4 -> confirmAReturn();
            case 5 -> isRunning = false;
            default -> System.out.println("Invalid option. Use 1, 2, 3, 4, or 5.");
        }
        return isRunning;
    }


    public void listAnItem() {
        System.out.println("\n=== LIST AN ITEM ===");

        String itemName = getNameFromInput();
        String itemDescription = getItemDescription();
        System.out.print("Enter cost per day: ");
        int costPerDay;
        try {
            costPerDay = getIntegerInput();
        } catch (NumberFormatException e) {
            System.out.println("Invalid input. Please enter a valid number for cost per day.");
            return;
        }
        saveItem(itemName, itemDescription, costPerDay);
    }

    private void saveItem(String itemName, String itemDescription, int costPerDay) {
        try {
            itemService.listItem(currentUser, itemName, itemDescription, costPerDay);
            System.out.println("Item listed successfully.");
        } catch (RentalTrackerException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    private String getItemDescription() {
        String itemDescription = "";
        while (itemDescription.isEmpty()) {
            System.out.print("Enter item description: ");
            itemDescription = scanner.nextLine().trim();
            if (itemDescription.isEmpty()) {
                System.out.println("Item description is empty. You sure you want to continue? (Y/N)");
                String continueChoice = scanner.nextLine().trim().toLowerCase();
                if (!continueChoice.isEmpty() && continueChoice.charAt(0) == 'y') {
                    break;
                }
            }
        }
        return itemDescription;
    }

    public void viewMyInventory() {
        Pagination<Item> pagination = new Pagination<>();
        int index = 0;

        while (true) {
            try {
                List<Item> items = itemService.getInventory(currentUser);
                List<Item> currentList = pagination.listOfFiveEntities(items, index);
                resetPaginationState();

                printMyInventorySection(items, currentList, pagination, index);
                try {
                    Integer choice = getIntegerFromUser();
                    if (choice == null) return;
                    index = handlePageNavigation(choice, index);

                    if (isChoiceInRange(choice, currentList)) {
                        Item item = currentList.get(choice - 1);
                        relistOrDelistItem(item);
                    } else if (isInputUnknownCommand(choice)) {
                        System.out.println("Unknown command");
                    }
                } catch (NumberFormatException e) {
                    System.out.println("Invalid input. Please enter a number");
                }
            } catch (RentalTrackerException e) {
                System.out.println("Error: " + e.getMessage());
                return;
            }
        }

    }

    private void printMyInventorySection(List<Item> items, List<Item> currentList, Pagination<Item> pagination, int index) {
        System.out.println("\n=== MY INVENTORY ===");
        if (items.isEmpty()) {
            System.out.println("You have no items listed.");
        } else {
            printInventoryWithPageNavigation(currentList, pagination, index, items);
        }

        printBackToMenuOption();
    }

    private void printBackToMenuOption() {
        System.out.println(lastNum + 1 + ") " + "Back to menu");
    }

    private void printInventoryWithPageNavigation(List<Item> currentList, Pagination<Item> pagination, int index, List<Item> items) {
        for (int i = 0; i < currentList.size(); i++) {
            System.out.println(i + 1 + ") " + currentList.get(i).getName()
                    + " " + currentList.get(i).getStatus().toString().toLowerCase());
        }

        lastNum = currentList.size();

        showPrevAndNextPageOptions(pagination, index, items.size());
    }

    private static boolean isChoiceInRange(Integer choice, List<?> currentList) {
        return choice > 0 && choice <= currentList.size();
    }

    private Integer getIntegerFromUser() {
        System.out.print("> ");
        int choice = getIntegerInput();
        if (choice == lastNum + 1) {
            return null;
        }
        return choice;
    }

    private void relistOrDelistItem(Item item) {
        while (true) {
            printItemDetailsWithInventoryOptions(item);
            try {
                System.out.print("> ");
                int choice1 = getIntegerInput();
                if (choice1 == 1) {
                    if (item.getStatus() == ItemStatus.AVAILABLE || item.getStatus() == ItemStatus.RENTED) {
                        itemService.delist(currentUser, item.getId());
                        System.out.println("Item delisted successfully.");
                    } else {
                        itemService.relist(currentUser, item.getId());
                        System.out.println("Item relisted successfully.");
                    }
                    break;
                } else if (choice1 == 2) {
                    break;
                } else {
                    System.out.println("Unknown command");
                }
            } catch (NumberFormatException e) {
                System.out.println("Invalid input. Please enter a number");
            }
        }
    }

    private void printItemDetailsWithInventoryOptions(Item item) {
        printItemDetails(item);
        if (item.getStatus() == ItemStatus.AVAILABLE || item.getStatus() == ItemStatus.RENTED) {
            System.out.println("1) Delist item");
        } else {
            System.out.println("1) Relist item");
        }
        System.out.println("2) Back to list");
    }

    public void browseListings() {
        Pagination<Item> pagination = new Pagination<>();
        int index = 0;
        while (true) {
            try {
                List<Item> items = itemService.getListings(currentUser);
                List<Item> currentList = pagination.listOfFiveEntities(items, index);
                resetPaginationState();

                printRecordARentalSection(items, currentList, pagination, index);
                try {
                    Integer choice = getIntegerFromUser();
                    if (choice == null) return;
                    index = handlePageNavigation(choice, index);
                    if (isChoiceInRange(choice, currentList)) {
                        Item item = currentList.get(choice - 1);
                        while (true) {
                            printItemDetailsWithRecordARentalOptions(item);
                            try {
                                System.out.print("> ");
                                int choice1 = getIntegerInput();
                                if (choice1 == 1) {
                                    browseListings(item);
                                    index = 0;
                                    break;
                                } else if (choice1 == 2) {
                                    break;
                                } else {
                                    System.out.println("Unknown command");
                                }
                            } catch (NumberFormatException e) {
                                System.out.println("Invalid input. Please enter a number");
                            }
                        }
                    } else if (isInputUnknownCommand(choice)) {
                        System.out.println("Unknown command");
                    }
                } catch (NumberFormatException e) {
                    System.out.println("Invalid input. Please enter a number");
                }
            } catch (RentalTrackerException e) {
                System.out.println("Error: " + e.getMessage());
                return;
            }
        }
    }

    private void browseListings(Item item) {
        int duration = getDurationFromUsersInput();
        rentalService.recordARental(currentUser, duration, item.getId());
        System.out.println("Item successfully rented");
    }

    private void printRecordARentalSection(List<Item> items, List<Item> currentList, Pagination<Item> pagination, int index) {
        System.out.println("\n=== Listings === ");
        if (items.isEmpty()) {
            System.out.println("There are no available items at the moment");
        } else {
            printAvailableItemsWithPageNavigation(currentList, pagination, index, items);
        }

        printBackToMenuOption();
    }

    private void printItemDetailsWithRecordARentalOptions(Item item) {
        printItemDetails(item);
        System.out.println("1) Record a rental");
        System.out.println("2) Back to list");
    }

    private void printAvailableItemsWithPageNavigation(List<Item> currentList, Pagination<Item> pagination, int index, List<Item> items) {
        for (int i = 0; i < currentList.size(); i++) {
            System.out.println(i + 1 + ") " + currentList.get(i).getName()
                    + " " + currentList.get(i).getCostPerDay() + "/day" + " " + currentList.get(i).getOwner().getName());
        }

        lastNum = currentList.size();

        showPrevAndNextPageOptions(pagination, index, items.size());
    }

    private int getDurationFromUsersInput() {
        int duration;
        while (true) {
            try {
                System.out.print("Enter duration of days: ");
                duration = getIntegerInput();
                break;
            } catch (NumberFormatException e) {
                System.out.println("Invalid input. Please enter a number");
            }
        }
        return duration;
    }

    public void confirmAReturn() {
        Pagination<Rental> pagination = new Pagination<>();
        int index = 0;
        while (true) {
            try {
                List<Rental> rentals = rentalService.findAllActiveRentalsSortedByDueDate(currentUser);
                List<Rental> currentList = pagination.listOfFiveEntities(rentals, index);
                resetPaginationState();

                printConfirmAReturnSection(rentals, currentList, pagination, index);
                try {
                    Integer choice = getIntegerFromUser();
                    if (choice == null) return;
                    index = handlePageNavigation(choice, index);
                    if (isChoiceInRange(choice, currentList)) {
                        Rental rental = rentalService.findById(choice);
                        while (true) {
                            try {
                                printRentalDetailsWithConfirmAReturnOptions(rental);
                                System.out.print("> ");

                                int choice1 = getIntegerInput();

                                if (choice1 == 1) {
                                    rentalService.confirmAReturn(currentUser, rental.getId());
                                    System.out.println("Rental returned");
                                    index = 0;
                                    break;
                                } else if (choice1 == 2) {
                                    break;
                                } else {
                                    System.out.println("Unknown command");
                                }
                            } catch (NumberFormatException e) {
                                System.out.println("Invalid input. Please enter a number");
                            }
                        }
                    } else if (isInputUnknownCommand(choice)) {
                        System.out.println("Unknown command");
                    }
                } catch (NumberFormatException e) {
                    System.out.println("Invalid input. Please enter a number");
                }
            } catch (RentalTrackerException e) {
                System.out.println("Error: " + e.getMessage());
                return;
            }
        }
    }

    private void printRentalDetailsWithConfirmAReturnOptions(Rental rental) {
        printRentalDetails(rental);
        System.out.println("1) Confirm return");
        System.out.println("2) Back to list");
    }

    private void printConfirmAReturnSection(List<Rental> rentals, List<Rental> currentList, Pagination<Rental> pagination, int index) {
        System.out.println("\n=== Confirm a return ===");
        if (rentals.isEmpty()) {
            System.out.println("There are no active rentals at the moment");
        } else {
            printRentalsWithPageNavigation(currentList, pagination, index, rentals);
        }
        printBackToMenuOption();
    }

    private void printRentalsWithPageNavigation(List<Rental> currentList, Pagination<Rental> pagination, int index, List<Rental> rentals) {
        for (int i = 0; i < currentList.size(); i++) {
            Rental rental = currentList.get(i);
            System.out.println(
                    i + 1 + ") " + rental.getItem().getName() + ": " + rental.getRenter().getName());
        }

        lastNum = currentList.size();

        showPrevAndNextPageOptions(pagination, index, rentals.size());
    }

    private boolean isInputUnknownCommand(Integer choice) {
        return choice > lastNum || choice < 1;
    }

    private String getNameFromInput() {
        System.out.print("Enter item name: ");
        String name = scanner.nextLine().trim();
        while (name.isEmpty()) {
            System.out.println("Item name" + " cannot be empty. Please enter a valid name.");
            System.out.print("Enter item name: ");
            name = scanner.nextLine().trim();
        }
        return name;
    }

    private void printMainMenu() {
        System.out.println("\n=== Rental tracker ===");
        System.out.println("1) List an item");
        System.out.println("2) View my inventory");
        System.out.println("3) Browse listings");
        System.out.println("4) Confirm a return");
        System.out.println("5) Exit");
    }

    private void printItemDetails(Item item) {
        System.out.println("=== " + item.getName() + " ===");
        System.out.println("description: " + item.getDescription());
        System.out.println("cost per day: " + item.getCostPerDay());
        System.out.println("status: " + item.getStatus());
        System.out.println("owner: " + item.getOwner().getName());
        System.out.println("listed: " + item.getCreatedAt().format(FORMATTER));
    }

    private void printRentalDetails(Rental rental) {
        System.out.println("=== " + rental.getItem().getName() + " ===");
        System.out.println("renter " + rental.getRenter().getName());
        System.out.println("start " + rental.getStartTime().format(FORMATTER));
        System.out.println("end " + rental.getEndTime().format(FORMATTER));
        System.out.println("status " + rental.getStatus());
    }

    private int handlePageNavigation(int choice, int index) {
        if (isNext && choice == lastNum) {
            index += 5;
        } else {
            if (isPrev && (choice == lastNum - 1 || (!isNext && choice == lastNum))) {
                index -= 5;
            }
        }
        return index;
    }

    private void showPrevAndNextPageOptions(Pagination<?> pagination, int index, int listSize) {
        if (pagination.hasPrev(index)) {
            lastNum += 1;
            System.out.println(lastNum + ") " + "Previous page");
            isPrev = true;
        }
        if (pagination.hasNext(listSize, index)) {
            lastNum += 1;
            System.out.println(lastNum + ") " + "Next page");
            isNext = true;
        }
    }

    private int getIntegerInput() {
        return Integer.parseInt(scanner.nextLine().trim());
    }

    private void resetPaginationState() {
        lastNum = 0;
        isPrev = false;
        isNext = false;
    }
}
