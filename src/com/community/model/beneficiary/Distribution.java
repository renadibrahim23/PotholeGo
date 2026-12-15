package com.community.model.beneficiary;

import java.time.LocalDate;

public class Distribution {
    private int id;
    private int enrollmentId;
    private int resourceServiceId;
    private double quantity;
    private LocalDate deliveredAt = LocalDate.now();
    private int deliveredByUserId;
    private String notes;

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getEnrollmentId() {
        return enrollmentId;
    }

    public void setEnrollmentId(int enrollmentId) {
        this.enrollmentId = enrollmentId;
    }

    public int getResourceServiceId() {
        return resourceServiceId;
    }

    public void setResourceServiceId(int resourceServiceId) {
        this.resourceServiceId = resourceServiceId;
    }

    public double getQuantity() {
        return quantity;
    }

    public void setQuantity(double quantity) {
        this.quantity = quantity;
    }

    public LocalDate getDeliveredAt() {
        return deliveredAt;
    }

    public void setDeliveredAt(LocalDate deliveredAt) {
        this.deliveredAt = deliveredAt;
    }

    public int getDeliveredByUserId() {
        return deliveredByUserId;
    }

    public void setDeliveredByUserId(int deliveredByUserId) {
        this.deliveredByUserId = deliveredByUserId;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}
