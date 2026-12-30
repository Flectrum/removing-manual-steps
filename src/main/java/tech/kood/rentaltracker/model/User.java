package tech.kood.rentaltracker.model;

import java.sql.Timestamp;

public class User {

    private int id;
    private String name;
    private String passwordHash;
    private Timestamp createdAt;

    public User(String name) {
        this.name = name;
    }

    public User(int id, String name) {
        this.id = id;
        this.name = name;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public User(String name, String passwordHash) {
        this.name = name;
        this.passwordHash = passwordHash;

    }

    public User(int id, String name, String passwordHash) {
        this.id = id;
        this.name = name;
        this.passwordHash = passwordHash;
    }
//    public User(String name, String password, Timestamp createdAt) {
//        this.name = name;
//        this.password = password;
//        this.createdAt = createdAt;
//    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

}
