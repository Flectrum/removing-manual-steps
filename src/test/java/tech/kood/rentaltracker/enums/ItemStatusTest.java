package tech.kood.rentaltracker.enums;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class ItemStatusTest {
    @Test
    void availableCantBeAvailable() {
        assertFalse(ItemStatus.AVAILABLE.canTransitionTo(ItemStatus.AVAILABLE));
    }
    @Test
    void rentedCantBeRented() {
        assertFalse(ItemStatus.RENTED.canTransitionTo(ItemStatus.RENTED));
    }
    @Test
    void unlistedCantBeUnlisted() {
        assertFalse(ItemStatus.UNLISTED.canTransitionTo(ItemStatus.UNLISTED));
    }
    @Test
    void availableCanBeRented() {
        assertTrue(ItemStatus.AVAILABLE.canTransitionTo(ItemStatus.RENTED));
    }
    @Test
    void availableCanBeUnlisted() {
        assertTrue(ItemStatus.AVAILABLE.canTransitionTo(ItemStatus.UNLISTED));
    }
    @Test
    void rentedCanBeUnlisted() {
        assertTrue(ItemStatus.RENTED.canTransitionTo(ItemStatus.UNLISTED));
    }
    @Test
    void rentedCanBeAvailable() {
        assertTrue(ItemStatus.RENTED.canTransitionTo(ItemStatus.AVAILABLE));
    }
    @Test
    void unlistedCanBeAvailable() {
        assertTrue(ItemStatus.UNLISTED.canTransitionTo(ItemStatus.AVAILABLE));
    }
    @Test
    void unlistedCantBeRented() {
        assertFalse(ItemStatus.UNLISTED.canTransitionTo(ItemStatus.RENTED));
    }
}
