package com.community.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.community.database.DatabaseConnection;
import com.community.model.event.Event;
import com.community.model.event.EventStatus;
import com.community.model.event.EventType;

@Repository
public class EventRepository {
    private static final String EVENT_COLUMNS =
            "SELECT id, title, description, event_type, starts_at, ends_at, location, district_id, created_by, "
                    + "ticket_price, status FROM events ";

    private final DatabaseConnection db = DatabaseConnection.getInstance();

    public Event create(Event event) {
        synchronized (db) {
            try (ResultSet rs = db.query(
                    "INSERT INTO events (title, description, event_type, starts_at, ends_at, location, district_id, "
                            + "created_by, ticket_price, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id",
                    event.getTitle(), event.getDescription(), event.getType().name(),
                    Timestamp.valueOf(event.getStartsAt()), Timestamp.valueOf(event.getEndsAt()),
                    event.getLocation(), event.getDistrictId(), event.getCreatedBy(),
                    event.getTicketPrice(), event.getStatus().name())) {
                rs.next();
                event.setId(rs.getInt("id"));
                return event;
            } catch (SQLException e) {
                throw new IllegalStateException("Could not create event", e);
            }
        }
    }

    public boolean update(Event event) {
        synchronized (db) {
            try {
                return db.execute(
                        "UPDATE events SET title = ?, description = ?, event_type = ?, starts_at = ?, "
                                + "ends_at = ?, location = ?, district_id = ?, ticket_price = ? WHERE id = ?",
                        event.getTitle(), event.getDescription(), event.getType().name(),
                        Timestamp.valueOf(event.getStartsAt()), Timestamp.valueOf(event.getEndsAt()),
                        event.getLocation(), event.getDistrictId(), event.getTicketPrice(), event.getId()) > 0;
            } catch (SQLException e) {
                throw new IllegalStateException("Could not update event", e);
            }
        }
    }

    public boolean updateStatus(int id, EventStatus status) {
        synchronized (db) {
            try {
                return db.execute("UPDATE events SET status = ? WHERE id = ?", status.name(), id) > 0;
            } catch (SQLException e) {
                throw new IllegalStateException("Could not update event status", e);
            }
        }
    }

    public List<Event> findPublished() {
        return find(EVENT_COLUMNS + "WHERE status = 'PUBLISHED' ORDER BY starts_at, id");
    }

    public List<Event> findAll() {
        return find(EVENT_COLUMNS + "ORDER BY starts_at, id");
    }

    public Optional<Event> findById(int id) {
        List<Event> events = find(EVENT_COLUMNS + "WHERE id = ?", id);
        return events.stream().findFirst();
    }

    private List<Event> find(String sql, Object... params) {
        synchronized (db) {
            try (ResultSet rs = db.query(sql, params)) {
                List<Event> events = new ArrayList<>();
                while (rs.next()) {
                    events.add(fromRow(rs));
                }
                return events;
            } catch (SQLException e) {
                throw new IllegalStateException("Could not load events", e);
            }
        }
    }

    private static Event fromRow(ResultSet rs) throws SQLException {
        Event event = new Event(
                rs.getInt("id"),
                rs.getString("title"),
                rs.getString("description"),
                EventType.valueOf(rs.getString("event_type")),
                rs.getTimestamp("starts_at").toLocalDateTime(),
                rs.getTimestamp("ends_at").toLocalDateTime(),
                rs.getString("location"),
                rs.getDouble("ticket_price"),
                EventStatus.valueOf(rs.getString("status")));
        int districtId = rs.getInt("district_id");
        event.setDistrictId(rs.wasNull() ? null : districtId);
        int createdBy = rs.getInt("created_by");
        event.setCreatedBy(rs.wasNull() ? null : createdBy);
        return event;
    }
}
