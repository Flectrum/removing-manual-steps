package tech.kood.rentaltracker.service;

import tech.kood.rentaltracker.enums.ItemStatus;
import tech.kood.rentaltracker.exception.EntityNotFoundException;
import tech.kood.rentaltracker.exception.ValidationException;
import tech.kood.rentaltracker.infrastructure.AppLogger;
import tech.kood.rentaltracker.model.Item;
import tech.kood.rentaltracker.model.User;
import tech.kood.rentaltracker.model.validator.ItemValidator;
import tech.kood.rentaltracker.repository.ItemRepository;
import tech.kood.rentaltracker.repository.RentalRepository;

import java.util.LinkedHashMap;
import java.util.List;

public class ItemService {
    private final ItemRepository itemRepository;
    private final RentalRepository rentalRepository;

    public ItemService(ItemRepository itemRepository, RentalRepository rentalRepository) {
        this.itemRepository = itemRepository;
        this.rentalRepository = rentalRepository;
    }

    public void delist(User currentUser, int itemId) {
        Item item = getItem(itemId);
        validateOwner(currentUser, item, "item.unlist_failed");
        if (!item.getStatus().canTransitionTo(ItemStatus.UNLISTED)) {
            LinkedHashMap<String, Object> context = new LinkedHashMap<>();
            context.put("entity", "Item");
            context.put("item_id", itemId);
            context.put("reason", "item_already_unlisted");
            AppLogger.warn("item.unlist_failed", context);
            throw new ValidationException("Item is already unlisted");
        }

        item.setStatus(ItemStatus.UNLISTED);
        itemRepository.update(item);
    }

    public void relist(User currentUser, int itemId) {
        Item item = getItem(itemId);
        validateOwner(currentUser, item, "item.relist_failed");
        if (!item.getStatus().canTransitionTo(ItemStatus.AVAILABLE)) {
            LinkedHashMap<String, Object> context = new LinkedHashMap<>();
            context.put("entity", "Item");
            context.put("item_id", itemId);
            context.put("reason", "item_already_available");
            AppLogger.warn("item.relist_failed", context);
            throw new ValidationException("Item is already available");
        }
        if (rentalRepository.hasActiveRental(itemId)) {
            LinkedHashMap<String, Object> context = new LinkedHashMap<>();
            context.put("entity", "Item");
            context.put("item_id", itemId);
            context.put("reason", "has_active_rental");
            AppLogger.warn("item.relist_failed", context);
            throw new ValidationException("Item has an active rental and cannot be relisted");
        }
        item.setStatus(ItemStatus.AVAILABLE);
        itemRepository.update(item);
    }

    private static void validateOwner(User currentUser, Item item, String failedOperation) {
        if (currentUser.getId() != item.getOwner().getId()) {
            LinkedHashMap<String, Object> context = new LinkedHashMap<>();
            context.put("entity", "Item");
            context.put("item_id", item.getId());
            context.put("reason", "user_is_not_owner");
            AppLogger.warn(failedOperation, context);
            throw new ValidationException("You are not the owner of this item.");
        }
    }

    public void listItem(User currentUser, String name, String description, int costPerDay) {
        Item item = new Item(currentUser, name, description, costPerDay);
        ItemValidator.validate(item);
        item.setStatus(ItemStatus.AVAILABLE);
        int id = itemRepository.save(item);
        LinkedHashMap<String, Object> context = new LinkedHashMap<>();
        context.put("item_id", id);
        context.put("owner_id", item.getOwner().getId());
        context.put("item_name", item.getName());
        AppLogger.info("item.listed", context);
    }

    public List<Item> getInventory(User currentUser) {
        return itemRepository.findAllByOwnerId(currentUser.getId());
    }

    public Item getItem(int itemId) {
        return itemRepository.findById(itemId).orElseThrow(() ->
        {
            LinkedHashMap<String, Object> context = new LinkedHashMap<>();
            context.put("entity", "Item");
            context.put("item_id", itemId);
            context.put("reason", "not_found");
            AppLogger.warn("item.lookup_failed", context);
          return new EntityNotFoundException("Item not found");
        });
    }

    public List<Item> getListings(User currentUser) {
        return itemRepository.findAllByStatusAndOwnerIdNot(ItemStatus.AVAILABLE, currentUser.getId());
    }
}
