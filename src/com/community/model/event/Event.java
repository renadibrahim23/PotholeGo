package com.community.model.event;

import java.time.LocalDateTime;

public class Event {
    private int id;
    private String title;
    private String description;
    private EventType type;
    private LocalDateTime startsAt;
    private LocalDateTime endsAt;
    private String location;
    private Integer districtId;
    private Integer createdBy;
    private double ticketPrice;
    private EventStatus status;

    public Event(int id, String title, String description, EventType type, LocalDateTime startsAt,
            LocalDateTime endsAt, String location, EventStatus status) {
        this(id, title, description, type, startsAt, endsAt, location, 0, status);
    }

    public Event(int id, String title, String description, EventType type, LocalDateTime startsAt,
            LocalDateTime endsAt, String location, double ticketPrice, EventStatus status) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.type = type;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.location = location;
        this.ticketPrice = ticketPrice;
        this.status = status;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public EventType getType() {
        return type;
    }

    public void setType(EventType type) {
        this.type = type;
    }

    public LocalDateTime getStartsAt() {
        return startsAt;
    }

    public void setStartsAt(LocalDateTime startsAt) {
        this.startsAt = startsAt;
    }

    public LocalDateTime getEndsAt() {
        return endsAt;
    }

    public void setEndsAt(LocalDateTime endsAt) {
        this.endsAt = endsAt;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public Integer getDistrictId() {
        return districtId;
    }

    public void setDistrictId(Integer districtId) {
        this.districtId = districtId;
    }

    public Integer getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(Integer createdBy) {
        this.createdBy = createdBy;
    }

    public double getTicketPrice() {
        return ticketPrice;
    }

    public void setTicketPrice(double ticketPrice) {
        this.ticketPrice = ticketPrice;
    }

    public EventStatus getStatus() {
        return status;
    }

    public void setStatus(EventStatus status) {
        this.status = status;
    }
}
