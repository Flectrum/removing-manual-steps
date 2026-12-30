package tech.kood.rentaltracker.service;

import java.util.Map;
import java.util.Optional;

import com.password4j.Password;

import tech.kood.rentaltracker.exception.PersistenceException;
import tech.kood.rentaltracker.exception.ValidationException;
import tech.kood.rentaltracker.infrastructure.AppLogger;
import tech.kood.rentaltracker.model.User;
import tech.kood.rentaltracker.model.validator.UserValidator;
import tech.kood.rentaltracker.repository.UserRepository;

public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;

    }

    public void createUser(String username) {
        if (userRepository.existsByUsername(username)) {
            throw new ValidationException("Username already exists");
        }
        User user = new User(username);
        userRepository.save(user);

    }

    public Optional<User> findFirstUser() {
        return userRepository.findById(1);
    }

    public User getOrCreateOwner(String username) {
        Optional<User> existingOwner = findFirstUser();

        if (existingOwner.isPresent()) {
            return existingOwner.get();
        }
        createUser(username);
        return findFirstUser().orElseThrow(
                () -> new PersistenceException("Created owner could not be found")
        );

    }

    public User register(String username, String password) {
        UserValidator.validateRegistration(username, password);

        if (userRepository.existsByUsername(username)) {
            throw new ValidationException("Username already exists");
        }
        String passwordHash = Password.hash(password)
                .addRandomSalt(16)
                .withArgon2()
                .getResult();

        User user = new User(username, passwordHash);

        User savedUser = userRepository.save(user);
        AppLogger.info("user.registered", Map.of("user_id", savedUser.getId()));

        return savedUser;

    }

    public User login(String username, String password) {
        try {

            UserValidator.validateLogin(username, password);
        } catch (ValidationException e) {
            AppLogger.warn("user.login.failed");
            throw e;

        }
        Optional<User> existingUser = userRepository.findByName(username);

        if (existingUser.isEmpty()) {
            AppLogger.warn("user.login.failed");
            throw new ValidationException("Invalid username or password");
        }

        User user = existingUser.get();
        String storedHash = user.getPasswordHash();

        if (storedHash == null || storedHash.isBlank()) {
            AppLogger.warn("user.login.failed");
            throw new ValidationException("Invalid username or password");
        }

        boolean matches = Password.check(password, storedHash)
                .withArgon2();

        if (!matches) {
            AppLogger.warn("user.login.failed");
            throw new ValidationException("Invalid username or password");

        }

        AppLogger.info("user.login", Map.of("user_id", user.getId()));
        return user;

    }

}
