package com.community.model.notification;

import java.time.OffsetDateTime;

// one in-app notification (user_notifications table), shown under the bell
public class InboxMessage {
    private final int id;
    private final String message;
    private final OffsetDateTime createdAt;
    private final boolean read;

    public InboxMessage(int id, String message, OffsetDateTime createdAt, boolean read) {
        this.id = id;
        this.message = message;
        this.createdAt = createdAt;
        this.read = read;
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
}
