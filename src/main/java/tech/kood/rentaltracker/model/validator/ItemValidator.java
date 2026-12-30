package tech.kood.rentaltracker.model.validator;

import tech.kood.rentaltracker.exception.ValidationException;
import tech.kood.rentaltracker.infrastructure.AppLogger;
import tech.kood.rentaltracker.model.Item;

import java.util.LinkedHashMap;

public class ItemValidator {

    private ItemValidator() {
    }

    public static void validate(Item item){
        validateName(item.getName());
        validateCostPerDay(item.getCostPerDay());
    }

    private static void validateCostPerDay(int costPerDay) {
        if(costPerDay < 0) {
            LinkedHashMap<String, Object> context = new LinkedHashMap<>();
            context.put("entity", "Item");
            context.put("field", "cost");
            context.put("reason", "negative");
            AppLogger.warn("validation.failed",context);
            throw new ValidationException("Cost per day cannot be negative. Please enter a valid amount.");
        }
    }

    private static void validateName(String name) {
        if(name == null || name.trim().isEmpty()) {
            LinkedHashMap<String, Object> context = new LinkedHashMap<>();
            context.put("entity", "Item");
            context.put("field", "name");
            context.put("reason", "empty");
            AppLogger.warn("validation.failed",context);
            throw new ValidationException("Item name cannot be empty.");
        }
    }
}
