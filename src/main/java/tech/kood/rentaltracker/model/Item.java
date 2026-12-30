package tech.kood.rentaltracker.model;

import tech.kood.rentaltracker.enums.ItemStatus;

import java.time.LocalDateTime;


public class Item {
    private int id;
    private User owner;
    private String name;
    private String description;
    private int costPerDay;
    private ItemStatus status;
    private LocalDateTime createdAt;


    public Item(int id, String name) {
        this.id = id;
        this.name = name;
    }

    public Item(User owner, String name, String description, int costPerDay) {
        this.owner = owner;
        this.name = name;
        this.description = description;
        this.costPerDay = costPerDay;
    }



    public Item(int id, User owner, String name, String description, int costPerDay, ItemStatus status, LocalDateTime createdAt) {
        this.id = id;
        this.owner = owner;
        this.name = name;
        this.description = description;
        this.costPerDay = costPerDay;
        this.status = status;
        this.createdAt = createdAt;
    }


    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public User getOwner() {
        return owner;
    }

    public void setOwner(User owner) {
        this.owner = owner;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public int getCostPerDay() {
        return costPerDay;
    }

    public ItemStatus getStatus() {
        return status;
    }

    public void setStatus(ItemStatus status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

}
