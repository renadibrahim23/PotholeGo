package com.community.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Repository;

import com.community.database.DatabaseConnection;
import com.community.model.notification.InboxMessage;

// user_notifications table: the in-app inbox behind the bell
@Repository
public class NotificationInboxRepository {
    private final DatabaseConnection db = DatabaseConnection.getInstance();

    public void add(int userId, String message) {
        synchronized (db) {
            try {
                db.execute("INSERT INTO user_notifications (user_id, message) VALUES (?, ?)", userId, message);
            } catch (SQLException e) {
                throw new IllegalStateException("Could not save notification", e);
            }
        }
    }

    // newest first, at most 50
    public List<InboxMessage> findForUser(int userId) {
        List<InboxMessage> result = new ArrayList<>();
        synchronized (db) {
            try (ResultSet rs = db.query("SELECT id, message, created_at, is_read FROM user_notifications "
                    + "WHERE user_id = ? ORDER BY created_at DESC, id DESC LIMIT 50", userId)) {
                while (rs.next()) {
                    result.add(new InboxMessage(rs.getInt("id"), rs.getString("message"),
                            rs.getObject("created_at", OffsetDateTime.class), rs.getBoolean("is_read")));
                }
            } catch (SQLException e) {
                throw new IllegalStateException("Could not load notifications", e);
            }
        }
        return result;
    }

    public int unreadCount(int userId) {
        synchronized (db) {
            try (ResultSet rs = db.query(
                    "SELECT COUNT(*) FROM user_notifications WHERE user_id = ? AND NOT is_read", userId)) {
                rs.next();
                return rs.getInt(1);
            } catch (SQLException e) {
                throw new IllegalStateException("Could not count notifications", e);
            }
        }
    }

    public void markAllRead(int userId) {
        synchronized (db) {
            try {
                db.execute("UPDATE user_notifications SET is_read = true WHERE user_id = ? AND NOT is_read", userId);
            } catch (SQLException e) {
                throw new IllegalStateException("Could not update notifications", e);
            }
        }
    }
}
