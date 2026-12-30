package tech.kood.rentaltracker.repository.impl;

import tech.kood.rentaltracker.enums.ItemStatus;
import tech.kood.rentaltracker.exception.DatabaseExceptionHandler;
import tech.kood.rentaltracker.exception.EntityNotFoundException;
import tech.kood.rentaltracker.exception.MappingException;
import tech.kood.rentaltracker.exception.PersistenceException;
import tech.kood.rentaltracker.model.Item;
import tech.kood.rentaltracker.model.User;
import tech.kood.rentaltracker.repository.ItemRepository;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ItemRepositoryImpl implements ItemRepository {
    private final Connection connection;
    private static final String SELECT_ITEM = "SELECT item_id, owner_id, username, item_name, description, cost_per_day, status, i.created_at  FROM listed_items AS i "
            + "JOIN users as u ON i.owner_id = u.id ";

    public ItemRepositoryImpl(Connection connection) {
        this.connection = connection;
    }

    @Override
    public int save(Item item) {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO listed_items (owner_id, item_name, description, cost_per_day, status) " +
                        "VALUES (?, ?, ?, ?, ?)",Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, item.getOwner().getId());
            statement.setString(2, item.getName());
            statement.setString(3, item.getDescription());
            statement.setInt(4, item.getCostPerDay());
            statement.setString(5, toDbStatus(item.getStatus()));
            int affectedRows = statement.executeUpdate();
            if(affectedRows != 1) {
                throw new PersistenceException("Item was not inserted");
            }
            try (ResultSet resultSet = statement.getGeneratedKeys()) {
                if (!resultSet.next()) {
                    throw new PersistenceException("Generated ID was not returned");
                }
                return resultSet.getInt(1);
            }
        } catch (SQLException e) {
            throw DatabaseExceptionHandler.handle(e, "item.create","Error occurred while saving item");
        }
    }

    @Override
    public void update(Item item) {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE listed_items " +
                        "SET status = ? " +
                        "WHERE item_id = ?")) {
            statement.setString(1, toDbStatus(item.getStatus()));
            statement.setInt(2, item.getId());
            int updatedRows = statement.executeUpdate();
            if(updatedRows == 0) {
                throw new EntityNotFoundException("Item with ID " + item.getId() + " not found");
            }
        } catch (SQLException e) {
            throw DatabaseExceptionHandler.handle(e,"item.update","Error occurred while updating item");
        }
    }

    @Override
    public Optional<Item> findById(int id) {
        Item item = null;
        try (PreparedStatement statement = connection.prepareStatement(
                SELECT_ITEM +
                        "WHERE item_id = ?")) {
            statement.setInt(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    item = mapRow(resultSet);
                }
            }
        } catch (SQLException e) {
            throw DatabaseExceptionHandler.handle(e, "item.find_by_id","Error occurred while finding items by ID: " + id);
        }
        return Optional.ofNullable(item);
    }

    @Override
    public List<Item> findByStatus(ItemStatus itemStatus) {
        List<Item> items = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                SELECT_ITEM +
                        "WHERE status = ?")) {
            statement.setString(1, toDbStatus(itemStatus));
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    items.add(mapRow(resultSet));
                }
            }
        } catch (SQLException e) {
            throw DatabaseExceptionHandler.handle(e, "item.find_by_status", "Error occurred finding items with status " + itemStatus);
        }
        return items;
    }

    @Override
    public List<Item> findAllByOwnerId(int ownerId) {
        List<Item> items = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                SELECT_ITEM +
                        "WHERE owner_id = ? " +
                        "ORDER BY i.item_id DESC")) {
            statement.setInt(1, ownerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    items.add(mapRow(resultSet));
                }
            }
        } catch (SQLException e) {
            throw DatabaseExceptionHandler.handle(e, "item.find_by_owner","Error occurred finding items with owner id: " + ownerId);
        }
        return items;
    }

    @Override
    public List<Item> findAllByStatusAndOwnerIdNot(ItemStatus itemStatus, int ownerId) {
        List<Item> items = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                SELECT_ITEM +
                        "WHERE status = ? " +
                        "AND owner_id != ?"
        )) {
            statement.setString(1, toDbStatus(itemStatus));
            statement.setInt(2, ownerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    items.add(mapRow(resultSet));
                }
            }
        } catch (SQLException e) {
            throw DatabaseExceptionHandler.handle(e, "item.find_all_by_status_and_owner_id_not","Error occurred finding items with owner id: " + ownerId);
        }
        return items;
    }


    private Item mapRow(ResultSet resultSet) throws SQLException {
        try{
        return new Item(
                resultSet.getInt("item_id"),

                new User(
                        resultSet.getInt("owner_id"),
                        resultSet.getString("username")),
                resultSet.getString("item_name"),
                resultSet.getString("description"),
                resultSet.getInt("cost_per_day"),
                fromDbStatus(resultSet.getString("status")),
                resultSet.getTimestamp("created_at").toLocalDateTime());
        } catch (RuntimeException e) {
                    throw new MappingException("Error occurred mapping item", e);
        }
    }

    private String toDbStatus(ItemStatus status) {
        return status.name().toLowerCase();
    }

    private ItemStatus fromDbStatus(String dbStatus) {
        return ItemStatus.valueOf(dbStatus.toUpperCase());
    }

}
