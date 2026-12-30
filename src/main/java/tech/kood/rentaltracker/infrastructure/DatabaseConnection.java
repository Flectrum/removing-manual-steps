package tech.kood.rentaltracker.infrastructure;

import tech.kood.rentaltracker.exception.PersistenceException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseConnection {

    private Connection connection;

    private String url;
    private String schemaResource;

    public DatabaseConnection(String url) {
        this.url = url;
        this.schemaResource = "schema.sql";

    }

    public DatabaseConnection(String url, String schemaResource) {
        this.url = url;
        this.schemaResource = schemaResource;
    }

    public Connection getConnection() {
        return connection;
    }

    public void connect() {

        try {
            connection = DriverManager.getConnection(url);
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA foreign_keys = ON");
            }

        } catch (SQLException e) {

            throw new PersistenceException("Database connection failed", e);

        }

    }

    protected InputStream openSchemaStream() {
        return getClass().getClassLoader().getResourceAsStream(schemaResource);
    }

    public void initializeDatabase() {
        InputStream inputStream = openSchemaStream();

        if (inputStream == null) {

            throw new PersistenceException(schemaResource + " file not found" );
        }

        InputStreamReader reader = new InputStreamReader(inputStream);
        String sqlText;
        try (BufferedReader bufferedReader = new BufferedReader(reader)) {

            String line = bufferedReader.readLine();
            StringBuilder sql = new StringBuilder();

            while (line != null) {
                sql.append(line);
                sql.append("\n");

                line = bufferedReader.readLine();

            }

            sqlText = sql.toString();

        } catch (IOException e) {
            throw new PersistenceException("Failed to read schema.sql", e);
        }

        try (Statement statement = connection.createStatement()) {
            String[] commands = sqlText.split(";");

            for (String command : commands) {
                if (!command.trim().isEmpty()) {
                    statement.execute(command);
                }

            }

        } catch (SQLException e) {
            throw new PersistenceException("Failed to execute or initialize the database schema", e);
        }
    }

    protected void closeConnection() throws SQLException {
        connection.close();
    }

    public void close() {
        if (connection != null) {
            try {
                closeConnection();

            } catch (SQLException e) {
                throw new PersistenceException("Failed to close database connection", e);
            }
        }
    }

}
