package tech.kood.rentaltracker.exception;

public class RentalTrackerException extends RuntimeException {
    public RentalTrackerException(String message) {
        super(message);
    }

  public RentalTrackerException(String message, Throwable cause) {
    super(message, cause);
  }
}
