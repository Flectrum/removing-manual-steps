package tech.kood.rentaltracker.repository;

import tech.kood.rentaltracker.enums.ItemStatus;
import tech.kood.rentaltracker.model.Item;

import java.util.List;
import java.util.Optional;

public interface ItemRepository {
    int save(Item item);
    void update(Item item);
    Optional<Item> findById(int id);
    List<Item> findByStatus(ItemStatus itemStatus);
    List<Item> findAllByOwnerId(int ownerId);
    List<Item> findAllByStatusAndOwnerIdNot(ItemStatus itemStatus, int userId);
}
