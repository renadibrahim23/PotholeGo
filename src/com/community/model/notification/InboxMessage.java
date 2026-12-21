package com.community.model.notification;

import java.time.OffsetDateTime;

// one in-app notification (user_notifications table), shown under the bell
public class InboxMessage {
    private final int id;
    private final String message;
    private final OffsetDateTime createdAt;
    private final boolean read;
    private final String deliveryNote;   // null = the email / SMS / push was sent

    public InboxMessage(int id, String message, OffsetDateTime createdAt, boolean read, String deliveryNote) {
        this.id = id;
        this.message = message;
        this.createdAt = createdAt;
        this.read = read;
        this.deliveryNote = deliveryNote;
    }

    public int getId() {
        return id;
    }

    public String getMessage() {
        return message;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public boolean isRead() {
        return read;
    }

    public String getDeliveryNote() {
        return deliveryNote;
    }
}
