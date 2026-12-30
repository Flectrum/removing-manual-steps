package tech.kood.rentaltracker.repository.impl;

import tech.kood.rentaltracker.enums.RentalStatus;
import tech.kood.rentaltracker.exception.DatabaseExceptionHandler;
import tech.kood.rentaltracker.exception.EntityNotFoundException;
import tech.kood.rentaltracker.exception.MappingException;
import tech.kood.rentaltracker.exception.PersistenceException;
import tech.kood.rentaltracker.model.Item;
import tech.kood.rentaltracker.model.Rental;
import tech.kood.rentaltracker.model.User;
import tech.kood.rentaltracker.repository.RentalRepository;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static tech.kood.rentaltracker.util.DateTimeUtils.FORMATTER;

public class RentalRepositoryImpl implements RentalRepository {
    private final Connection connection;

    public RentalRepositoryImpl(Connection connection) {
        this.connection = connection;
    }

    @Override
    public int save(Rental rental) {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO rentals(item_id, renter_id, start_time, end_time) " +
                        "values (?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, rental.getItem().getId());
            statement.setInt(2, rental.getRenter().getId());
            statement.setString(3, rental.getStartTime().format(FORMATTER));
            statement.setString(4, rental.getEndTime().format(FORMATTER));
            int affectedRows = statement.executeUpdate();
            if(affectedRows != 1) {
                throw new PersistenceException("Rental was not inserted");
            }
            try (ResultSet resultSet = statement.getGeneratedKeys()) {
                if (!resultSet.next()) {
                    throw new PersistenceException("Generated ID was not returned");
                }
                return resultSet.getInt(1);
            }
        } catch (SQLException e) {
            throw DatabaseExceptionHandler.handle(e, "rental.create","Error occurred while saving rental");
        }
    }

    @Override
    public void update(Rental rental) {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE rentals " +
                        "SET returned_at = ?," +
                        "status = ? " +
                        "WHERE rental_id = ?")) {
            statement.setString(1, rental.getReturnedAt().format(FORMATTER));
            statement.setString(2, toDbStatus(rental.getStatus()));
            statement.setInt(3, rental.getId());
            int updatedRows = statement.executeUpdate();
            if (updatedRows == 0) {
                throw new EntityNotFoundException("Rental with ID " + rental.getId() + " not found");
            }
        } catch (SQLException e) {
            throw DatabaseExceptionHandler.handle(e, "rental.update","Error occurred while updating rental's data ");
        }
    }

    @Override
    public Optional<Rental> findById(int id) {
        Rental rental = null;
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT r.rental_id, renter_id, r.item_id, i.item_name, u.username, start_time, end_time, returned_at, r.status FROM rentals as r "
                        +
                        "JOIN users as u ON r.renter_id = u.id " +
                        "JOIN listed_items as i ON r.item_id = i.item_id " +
                        "where rental_id = ?")) {
            statement.setInt(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    try {
                        String returnedAt = resultSet.getString("returned_at");
                        LocalDateTime returnedTime = returnedAt == null ? null : LocalDateTime.parse(returnedAt, FORMATTER);
                        rental = new Rental(
                                resultSet.getInt("rental_id"),
                                new Item(
                                        resultSet.getInt("item_id"),
                                        resultSet.getString("item_name")),
                                new User(
                                        resultSet.getInt("renter_id"),
                                        resultSet.getString("username")),
                                LocalDateTime.parse(resultSet.getString("start_time"), FORMATTER),
                                LocalDateTime.parse(resultSet.getString("end_time"), FORMATTER),
                                returnedTime,
                                fromDbStatus(resultSet.getString("status")));
                    } catch (RuntimeException e) {
                        throw new MappingException("Failed to map rental from database", e);
                    }
                }
            }
        } catch (SQLException e) {

            throw DatabaseExceptionHandler.handle(e, "rental.find_by_id","Error occurred while finding rental by id: " + id);
        }
        return Optional.ofNullable(rental);
    }

    @Override
    public List<Rental> findAll() {
        List<Rental> rentals = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT r.rental_id, renter_id, r.item_id, i.item_name, u.username, start_time, end_time, returned_at, r.status FROM rentals as r "
                        +
                        "JOIN users as u ON r.renter_id = u.id " +
                        "JOIN listed_items as i ON r.item_id = i.item_id")) {
            extractRentalsFromStatement(rentals, statement);
        } catch (SQLException e) {
            throw DatabaseExceptionHandler.handle(e, "rental.find_all","Error occurred while loading all rentals from database");
        }
        return rentals;
    }

    @Override
    public List<Rental> findByStatus(RentalStatus status) {
        List<Rental> rentals = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT r.rental_id, renter_id, r.item_id, i.item_name, u.username, start_time, end_time, returned_at, r.status FROM rentals as r "
                        +
                        "JOIN users as u ON r.renter_id = u.id " +
                        "JOIN listed_items as i ON r.item_id = i.item_id " +
                        "WHERE r.status = ?")) {
            statement.setString(1, toDbStatus(status));
            extractRentalsFromStatement(rentals, statement);
        } catch (SQLException e) {
            throw DatabaseExceptionHandler.handle(e, "rental.find_by_status","Error occurred while loading rentals with status " + status.toString());
        }
        return rentals;
    }

    private void extractRentalsFromStatement(List<Rental> rentals, PreparedStatement statement) throws SQLException {
        try (ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                try {
                    String returnedAt = resultSet.getString("returned_at");
                    LocalDateTime returnedTime = returnedAt == null ? null : LocalDateTime.parse(returnedAt, FORMATTER);
                    Rental rental = new Rental(
                            resultSet.getInt("rental_id"),
                            new Item(
                                    resultSet.getInt("item_id"),
                                    resultSet.getString("item_name")),
                            new User(
                                    resultSet.getInt("renter_id"),
                                    resultSet.getString("username")),
                            LocalDateTime.parse(resultSet.getString("start_time"), FORMATTER),
                            LocalDateTime.parse(resultSet.getString("end_time"), FORMATTER),
                            returnedTime,
                            fromDbStatus(resultSet.getString("status")));
                    rentals.add(rental);
                } catch (RuntimeException e) {
                    throw new MappingException("Failed to map rental from database", e);
                }
            }
        }
    }

    @Override
    public boolean hasActiveRental(int itemId) {
        String query = "SELECT 1 FROM rentals WHERE item_id = ? AND status = ? LIMIT 1";
        try (PreparedStatement statement = connection.prepareStatement(query)) {
            statement.setInt(1, itemId);
            statement.setString(2, toDbStatus(RentalStatus.ACTIVE));
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        } catch (SQLException e) {
            throw DatabaseExceptionHandler.handle(e, "rental.has_active_rental","Error occurred while checking active rental");
        }
    }

    @Override
    public List<Rental> findAllByStatusAndOwnerId(RentalStatus status, int ownerId) {
        List<Rental> rentals = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT r.rental_id, renter_id, r.item_id, i.item_name, u.username, start_time, end_time, returned_at, r.status FROM rentals as r "
                        +
                        "JOIN users as u ON r.renter_id = u.id " +
                        "JOIN listed_items as i ON r.item_id = i.item_id " +
                        "WHERE r.status = ? " +
                        "AND i.owner_id = ?")) {
            statement.setString(1, toDbStatus(status));
            statement.setInt(2, ownerId);
            extractRentalsFromStatement(rentals, statement);
        } catch (SQLException e) {
            throw DatabaseExceptionHandler.handle(e, "rental.find_all_by_status_and_owner_id", "Error occurred while loading rentals with status " + status.toString());
        }
        return rentals;
    }

    private String toDbStatus(RentalStatus status) {
        return status.name().toLowerCase();
    }

    private RentalStatus fromDbStatus(String dbStatus) {
        return RentalStatus.valueOf(dbStatus.toUpperCase());
    }
}
