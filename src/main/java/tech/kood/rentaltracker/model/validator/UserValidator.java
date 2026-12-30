package tech.kood.rentaltracker.model.validator;

import tech.kood.rentaltracker.exception.ValidationException;

public class UserValidator {

    private UserValidator() {
    }

    public static void validateRegistration(String username, String password) {

        if (username == null || username.isBlank()) {
            throw new ValidationException("Username cannot be empty");
        }

        if (password == null || password.isBlank()) {
            throw new ValidationException("Password cannot be empty");
        }

    }

    public static void validateLogin(String username, String password) {
        if (username == null || password == null || password.isBlank() || username.isBlank()) {
            throw new ValidationException("Invalid username or password");
        }
    }
}
