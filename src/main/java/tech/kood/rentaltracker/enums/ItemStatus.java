package tech.kood.rentaltracker.enums;

public enum ItemStatus {
    AVAILABLE,
    RENTED,
    UNLISTED;

    public boolean canTransitionTo(ItemStatus newStatus) {
        return switch (this) {
            case AVAILABLE -> newStatus == RENTED || newStatus == UNLISTED;
            case RENTED -> newStatus == AVAILABLE || newStatus == UNLISTED;
            case UNLISTED -> newStatus == AVAILABLE;
        };
    }
}
