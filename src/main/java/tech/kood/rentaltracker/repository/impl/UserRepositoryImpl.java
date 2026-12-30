package tech.kood.rentaltracker.repository.impl;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;

import tech.kood.rentaltracker.exception.DatabaseExceptionHandler;
import tech.kood.rentaltracker.exception.PersistenceException;
import tech.kood.rentaltracker.model.User;
import tech.kood.rentaltracker.repository.UserRepository;

public class UserRepositoryImpl implements UserRepository {

    private final Connection connection;

    public UserRepositoryImpl(Connection connection) {
        this.connection = connection;
    }

    protected ResultSet getGeneratedKeys(PreparedStatement statement) throws SQLException {
        return statement.getGeneratedKeys();
    }


    @Override
    public User save(User user) {
        try (PreparedStatement statement = connection.prepareStatement("INSERT INTO users(username,password) values (?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, user.getName());
            statement.setString(2, user.getPasswordHash());
            statement.executeUpdate();
            int id = 0;
            try (ResultSet resultSet = getGeneratedKeys(statement)) {
                if (resultSet.next()) {
                    id = resultSet.getInt(1);
                }
                if (id < 1) {
                    throw new PersistenceException("ID must be greater than 0");
                }
                return new User(id, user.getName(), user.getPasswordHash());
            }
        } catch (SQLException e) {
            throw DatabaseExceptionHandler.handle(e, "user.create","Error occurred while saving user");
        }
    }

    @Override
    public Optional<User> findByName(String name) {
        User user = null;
        try (PreparedStatement statement = connection
                .prepareStatement("SELECT id, username, password FROM users where username = ?")) {
            statement.setString(1, name);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    user = new User(
                            resultSet.getInt("id"),
                            resultSet.getString("username"),
                            resultSet.getString("password"));
                }
            }
        } catch (SQLException e) {
            throw DatabaseExceptionHandler.handle(e, "user.find_by_name", "Error occurred while finding user with name: " + name);
        }
        return Optional.ofNullable(user);
    }

    @Override
    public boolean existsByUsername(String username) {
        try (PreparedStatement statement = connection.prepareStatement("SELECT EXISTS ( "
                + "SELECT 1 FROM users WHERE  username = ?)")) {
            statement.setString(1, username);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getBoolean(1);
            }
        } catch (SQLException e) {
            throw DatabaseExceptionHandler.handle(e, "user.exists_by_username","Error occurred while finding user with name: " + username);
        }
    }

    @Override
    public Optional<User> findFirstUser() {
        User user = null;
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT id, username FROM users ORDER BY id ASC LIMIT 1")) {
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    user = new User(resultSet.getInt("id"),
                            resultSet.getString("username"));
                }
            }
        } catch (SQLException e) {
            throw DatabaseExceptionHandler.handle(e, "user.find_first_user","Error occurred while finding first user");
        }
        return Optional.ofNullable(user);
    }

    @Override
    public Optional<User> findById(int id) {
        User user = null;
        try (PreparedStatement statement
                = connection.prepareStatement("SELECT id, username FROM users where id = ?")) {
            statement.setInt(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    user = new User(
                            resultSet.getInt("id"),
                            resultSet.getString("username"));
                }
            }
        } catch (SQLException e) {
            throw DatabaseExceptionHandler.handle(e, "user.find_by_id","Error occurred while finding user by id: " + id);
        }
        return Optional.ofNullable(user);
    }
}
