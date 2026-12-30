package tech.kood.rentaltracker.model;

import tech.kood.rentaltracker.enums.RentalStatus;

import java.time.LocalDateTime;

public class Rental {
    private int id;
    private Item item;
    private User renter;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private LocalDateTime returnedAt;
    private RentalStatus status;

    public Rental(Item item, User renter, LocalDateTime startTime, LocalDateTime endTime) {
        this.item = item;
        this.renter = renter;
        this.startTime = startTime;
        this.endTime = endTime;
    }

    public Rental(int id, Item item, User renter, LocalDateTime startTime, LocalDateTime endTime, LocalDateTime returnedAt, RentalStatus status) {
        this.id = id;
        this.item = item;
        this.renter = renter;
        this.startTime = startTime;
        this.endTime = endTime;
        this.returnedAt = returnedAt;
        this.status = status;
    }

    public int getId() {
        return id;
    }

    public Item getItem() {
        return item;
    }

    public User getRenter() {
        return renter;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public LocalDateTime getReturnedAt() {
        return returnedAt;
    }

    public void setReturnedAt(LocalDateTime returnedAt) {
        this.returnedAt = returnedAt;
    }

    public RentalStatus getStatus() {
        return status;
    }

    public void setStatus(RentalStatus status) {
        this.status = status;
    }
}
