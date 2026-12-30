package tech.kood.rentaltracker.exception;

public class ConstraintViolationException extends RentalTrackerException {

    public ConstraintViolationException(String message, Throwable cause) {
        super(message, cause);
    }
}
