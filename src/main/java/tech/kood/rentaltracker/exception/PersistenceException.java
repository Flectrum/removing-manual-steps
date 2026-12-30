package tech.kood.rentaltracker.exception;

public class PersistenceException extends RentalTrackerException {
    public PersistenceException(String message) {
        super(message);
    }

    public PersistenceException(String message, Throwable cause) {
        super(message, cause);
    }
}
