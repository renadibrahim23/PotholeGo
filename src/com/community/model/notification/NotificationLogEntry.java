package com.community.model.notification;

import java.time.OffsetDateTime;

// one row of the admin notification log
public record NotificationLogEntry(
        int id,
        String recipient,
        String channel,
        String message,
        String status,
        String providerRef,
        String detail,
        OffsetDateTime sentAt) {
}
