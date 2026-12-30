package tech.kood.rentaltracker.repository;

import java.util.Optional;

import tech.kood.rentaltracker.model.User;

public interface UserRepository {
    User save(User user);
    Optional<User> findByName(String name);
    boolean existsByUsername(String username);
    Optional<User> findFirstUser();
    Optional<User> findById(int id);



}
