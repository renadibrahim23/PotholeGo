package com.community.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Repository;

import com.community.database.DatabaseConnection;
import com.community.model.notification.NotificationLogEntry;

// notification_log table: every message sent through a channel, whether it worked or not.
// (user_notifications is the separate in-app inbox behind the bell.)
@Repository
public class NotificationLogRepository {
    private final DatabaseConnection db = DatabaseConnection.getInstance();

    public void add(Integer userId, String recipient, String channel, String message,
                    boolean success, String providerRef, String detail) {
        synchronized (db) {
            try {
                db.execute("INSERT INTO notification_log "
                                + "(user_id, recipient_name, channel, message, status, provider_ref, detail) "
                                + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                        userId, recipient, channel, message, success ? "SENT" : "FAILED", providerRef, detail);
            } catch (SQLException e) {
                throw new IllegalStateException("Could not save notification log entry", e);
            }
        }
    }

    // newest first
    public List<NotificationLogEntry> findRecent(int limit) {
        List<NotificationLogEntry> result = new ArrayList<>();
        synchronized (db) {
            try (ResultSet rs = db.query("SELECT id, recipient_name, channel, message, status, provider_ref, "
                    + "detail, sent_at FROM notification_log ORDER BY sent_at DESC, id DESC LIMIT ?", limit)) {
                while (rs.next()) {
                    result.add(new NotificationLogEntry(rs.getInt("id"), rs.getString("recipient_name"),
                            rs.getString("channel"), rs.getString("message"), rs.getString("status"),
                            rs.getString("provider_ref"), rs.getString("detail"),
                            rs.getObject("sent_at", OffsetDateTime.class)));
                }
            } catch (SQLException e) {
                throw new IllegalStateException("Could not load notification log", e);
            }
        }
        return result;
    }
}
