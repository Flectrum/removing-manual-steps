package tech.kood.rentaltracker.service;

import tech.kood.rentaltracker.enums.ItemStatus;
import tech.kood.rentaltracker.enums.RentalStatus;
import tech.kood.rentaltracker.exception.EntityNotFoundException;
import tech.kood.rentaltracker.exception.PersistenceException;
import tech.kood.rentaltracker.exception.RentalTrackerException;
import tech.kood.rentaltracker.exception.ValidationException;
import tech.kood.rentaltracker.infrastructure.AppLogger;
import tech.kood.rentaltracker.infrastructure.TransactionManager;
import tech.kood.rentaltracker.model.Item;
import tech.kood.rentaltracker.model.Rental;
import tech.kood.rentaltracker.model.User;
import tech.kood.rentaltracker.model.validator.RentalValidator;
import tech.kood.rentaltracker.repository.ItemRepository;
import tech.kood.rentaltracker.repository.RentalRepository;
import tech.kood.rentaltracker.repository.UserRepository;

import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.*;

public class RentalService {
    private final Connection connection;
    private final RentalRepository rentalRepository;
    private final ItemRepository itemRepository;


    public RentalService(Connection connection, RentalRepository rentalRepository, ItemRepository itemRepository) {
        this.connection = connection;
        this.rentalRepository = rentalRepository;
        this.itemRepository = itemRepository;
    }

    public void recordARental(User currentUser, int duration, int itemId) {
        Item item;
        TransactionManager manager = new TransactionManager(connection);
        LocalDateTime startTime = LocalDateTime.now();
        LocalDateTime endTime = startTime.plusDays(duration);
        try {
            manager.begin();
            Optional<Item> itemFromDb = itemRepository.findById(itemId);
            if (itemFromDb.isEmpty()) {
                LinkedHashMap<String, Object> context = new LinkedHashMap<>();
                context.put("entity", "Item");
                context.put("item_id", itemId);
                context.put("reason", "not_found");
                AppLogger.warn("rental.creation_failed", context);
                throw new EntityNotFoundException("Item not found");
            } else {
                item = itemFromDb.get();
            }
            Rental rental = new Rental(item, currentUser, startTime,
                    endTime);
            RentalValidator.validate(rental);
            if (item.getStatus().canTransitionTo(ItemStatus.RENTED)) {
                item.setStatus(ItemStatus.RENTED);
            } else {
                LinkedHashMap<String, Object> context = new LinkedHashMap<>();
                context.put("entity", "Item");
                context.put("item_id", itemId);
                context.put("reason", "invalid_status_transition");
                AppLogger.warn("rental.creation_failed", context);
                throw new ValidationException("Can't change status to RENTED");
            }

            itemRepository.update(item);
            int rentalId = rentalRepository.save(rental);

            manager.commit();

            LinkedHashMap<String, Object> context = new LinkedHashMap<>();
            context.put("rental_id", rentalId);
            context.put("item_id", rental.getItem().getId());
            context.put("renter_id", rental.getRenter().getId());
            AppLogger.info("rental.created", context);
        } catch (RentalTrackerException e) {
            try {
                manager.rollbackIfTransactionAlive();
            } catch (PersistenceException ex) {
                e.addSuppressed(ex);
            }
            throw e;
        }
    }

    public void confirmAReturn(User currentUser, int rentalId) {
        Rental rental;
        TransactionManager manager = new TransactionManager(connection);
        try {
            manager.begin();
            Optional<Rental> rentalFromDb = rentalRepository.findById(rentalId);
            if (rentalFromDb.isEmpty()) {
                LinkedHashMap<String, Object> context = new LinkedHashMap<>();
                context.put("entity", "Rental");
                context.put("rental_id", rentalId);
                context.put("reason", "not_found");
                AppLogger.warn("rental.return_failed", context);
                throw new EntityNotFoundException("Rental not found");
            } else {
                rental = rentalFromDb.get();
            }
            if (rental.getStatus() == RentalStatus.ACTIVE) {
                Optional<Item> item = itemRepository.findById(rental.getItem().getId());
                if (item.isPresent()) {
                    if (currentUser.getId() != item.get().getOwner().getId()) {
                        LinkedHashMap<String, Object> context = new LinkedHashMap<>();
                        context.put("entity", "Rental");
                        context.put("rental_id", rentalId);
                        context.put("reason", "user_is_not_owner");
                        AppLogger.warn("rental.return_failed", context);
                        throw new ValidationException("You are not the owner of this item.");
                    }
                    if (item.get().getStatus() != ItemStatus.UNLISTED) {
                        if (item.get().getStatus() == ItemStatus.RENTED) {
                            item.get().setStatus(ItemStatus.AVAILABLE);
                        } else {
                            LinkedHashMap<String, Object> context = new LinkedHashMap<>();
                            context.put("entity", "Item");
                            context.put("item_id", item.get().getId());
                            context.put("reason", "item_not_rented");
                            AppLogger.warn("rental.return_failed", context);
                            throw new ValidationException("Item status is already 'Available'");
                        }
                    }
                    itemRepository.update(item.get());
                    rental.setStatus(RentalStatus.CLOSED);
                    rental.setReturnedAt(LocalDateTime.now());
                    rentalRepository.update(rental);
                    manager.commit();

                    LinkedHashMap<String, Object> context = new LinkedHashMap<>();
                    context.put("rental_id", rental.getId());
                    context.put("item_id", rental.getItem().getId());
                    context.put("owner_id", item.get().getOwner().getId());
                    AppLogger.info("return.confirmed", context);
                } else {
                    LinkedHashMap<String, Object> context = new LinkedHashMap<>();
                    context.put("entity", "Item");
                    context.put("item_id", rental.getItem().getId());
                    context.put("reason", "not_found");
                    AppLogger.warn("rental.return_failed", context);
                    throw new EntityNotFoundException("Item not found");
                }
            } else {
                LinkedHashMap<String, Object> context = new LinkedHashMap<>();
                context.put("entity", "Rental");
                context.put("rental_id", rentalId);
                context.put("reason", "rental_is_not_active");
                AppLogger.warn("rental.return_failed", context);
                throw new ValidationException("Rental is not active");
            }
        } catch (RentalTrackerException e) {
            try {
                manager.rollbackIfTransactionAlive();
            } catch (PersistenceException ex) {
                e.addSuppressed(ex);
            }
            throw e;
        }
    }


    public Rental findById(int id) {
        Optional<Rental> rental = rentalRepository.findById(id);
        if (rental.isEmpty()) {
            LinkedHashMap<String, Object> context = new LinkedHashMap<>();
            context.put("entity", "Rental");
            context.put("rental_id", id);
            context.put("reason", "not_found");
            AppLogger.warn("rental.lookup_failed", context);
            throw new EntityNotFoundException("Rental not found");
        }
        return rental.get();
    }

    private List<Rental> findAllActiveRentals(int userId) {
        return rentalRepository.findAllByStatusAndOwnerId(RentalStatus.ACTIVE, userId);
    }

    public List<Rental> findAllActiveRentalsSortedByDueDate(User currentUser) {
        List<Rental> list = findAllActiveRentals(currentUser.getId());
        list.sort(Comparator.comparing(Rental::getEndTime));
        return list;
    }
}
