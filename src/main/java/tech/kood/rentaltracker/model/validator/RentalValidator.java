package tech.kood.rentaltracker.model.validator;

import tech.kood.rentaltracker.exception.ValidationException;
import tech.kood.rentaltracker.infrastructure.AppLogger;
import tech.kood.rentaltracker.model.Rental;

import java.util.LinkedHashMap;

public class RentalValidator {

    private RentalValidator() {
    }

    public static void validate(Rental rental) {
        if(!rental.getStartTime().isBefore(rental.getEndTime())) {
            LinkedHashMap<String, Object> context = new LinkedHashMap<>();
            context.put("entity", "Rental");
            context.put("field", "duration");
            context.put("reason", "less_than_one");
            AppLogger.warn("validation.failed", context);
            throw new ValidationException("Rental duration must be at least 1 day");
        }
        if (rental.getRenter().getId() == rental.getItem().getOwner().getId()) {
            LinkedHashMap<String, Object> context = new LinkedHashMap<>();
            context.put("entity", "Rental");
            context.put("field", "renter_id");
            context.put("reason", "renter_is_owner");
            AppLogger.warn("validation.failed", context);
            throw new ValidationException("You cannot rent your own item.");
        }
    }
}
