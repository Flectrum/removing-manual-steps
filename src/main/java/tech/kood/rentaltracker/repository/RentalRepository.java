package tech.kood.rentaltracker.repository;

import tech.kood.rentaltracker.enums.RentalStatus;
import tech.kood.rentaltracker.model.Rental;

import java.util.List;
import java.util.Optional;

public interface RentalRepository {
    int save(Rental rental);

    void update(Rental rental);

    List<Rental> findAll();

    List<Rental> findByStatus(RentalStatus status);

    Optional<Rental> findById(int id);

    boolean hasActiveRental(int itemId);

    List<Rental> findAllByStatusAndOwnerId(RentalStatus status, int ownerId);
}

