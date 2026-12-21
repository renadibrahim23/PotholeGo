package com.community.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.community.database.DatabaseConnection;
import com.community.model.event.EventRegistration;

@Repository
public class EventRegistrationRepository {
    private static final String REGISTRATION_COLUMNS =
            "SELECT r.id, r.event_id, r.user_id, r.ticket_code, r.payment_method, r.payment_reference, "
                    + "r.amount_paid, r.registered_at, r.checked_in_at, r.checked_in_by, "
                    + "u.name AS resident_name, u.email AS resident_email "
                    + "FROM event_registrations r JOIN users u ON u.id = r.user_id ";

    private final DatabaseConnection db = DatabaseConnection.getInstance();

    public Optional<EventRegistration> create(EventRegistration registration) {
        synchronized (db) {
            try (ResultSet rs = db.query(
                    "INSERT INTO event_registrations "
                            + "(event_id, user_id, ticket_code, payment_method, payment_reference, amount_paid) "
                            + "VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT (event_id, user_id) DO NOTHING "
                            + "RETURNING id, registered_at",
                    registration.getEventId(), registration.getUserId(), registration.getTicketCode(),
                    registration.getPaymentMethod(), registration.getPaymentReference(),
                    registration.getAmountPaid())) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                registration.setId(rs.getInt("id"));
                registration.setRegisteredAt(rs.getTimestamp("registered_at").toLocalDateTime());
                return Optional.of(registration);
            } catch (SQLException e) {
                throw new IllegalStateException("Could not register for event", e);
            }
        }
    }

    public Optional<EventRegistration> findForEventAndUser(int eventId, int userId) {
        return findOne(REGISTRATION_COLUMNS + "WHERE r.event_id = ? AND r.user_id = ?", eventId, userId);
    }

    public Map<Integer, Boolean> findAttendanceByEventForUser(int userId) {
        synchronized (db) {
            try (ResultSet rs = db.query(
                    "SELECT event_id, checked_in_at FROM event_registrations WHERE user_id = ?", userId)) {
                Map<Integer, Boolean> attendanceByEvent = new HashMap<>();
                while (rs.next()) {
                    attendanceByEvent.put(rs.getInt("event_id"), rs.getTimestamp("checked_in_at") != null);
                }
                return attendanceByEvent;
            } catch (SQLException e) {
                throw new IllegalStateException("Could not load user event attendance", e);
            }
        }
    }

    public Optional<EventRegistration> findForEventAndRegistrationId(int eventId, int registrationId) {
        return findOne(REGISTRATION_COLUMNS + "WHERE r.event_id = ? AND r.id = ?", eventId, registrationId);
    }

    public List<EventRegistration> findAttendees(int eventId) {
        synchronized (db) {
            try (ResultSet rs = db.query(
                    REGISTRATION_COLUMNS + "WHERE r.event_id = ? ORDER BY r.registered_at, r.id", eventId)) {
                List<EventRegistration> registrations = new ArrayList<>();
                while (rs.next()) {
                    registrations.add(fromRow(rs));
                }
                return registrations;
            } catch (SQLException e) {
                throw new IllegalStateException("Could not load event attendees", e);
            }
        }
    }

    public boolean markAttended(int eventId, int registrationId, int adminId) {
        synchronized (db) {
            try {
                return db.execute(
                        "UPDATE event_registrations SET checked_in_at = CURRENT_TIMESTAMP, checked_in_by = ? "
                                + "WHERE event_id = ? AND id = ? AND checked_in_at IS NULL",
                        adminId, eventId, registrationId) > 0;
            } catch (SQLException e) {
                throw new IllegalStateException("Could not check in event attendee", e);
            }
        }
    }

    public boolean isCheckedInByPaymentReference(String paymentReference) {
        synchronized (db) {
            try (ResultSet rs = db.query("SELECT 1 FROM event_registrations "
                    + "WHERE payment_reference = ? AND checked_in_at IS NOT NULL", paymentReference)) {
                return rs.next();
            } catch (SQLException e) {
                throw new IllegalStateException("Could not check event registration", e);
            }
        }
    }

    // a refunded ticket is cancelled: the resident can register again later
    public boolean deleteByPaymentReference(String paymentReference) {
        synchronized (db) {
            try {
                return db.execute("DELETE FROM event_registrations WHERE payment_reference = ?",
                        paymentReference) > 0;
            } catch (SQLException e) {
                throw new IllegalStateException("Could not cancel event registration", e);
            }
        }
    }

    private Optional<EventRegistration> findOne(String sql, Object... params) {
        synchronized (db) {
            try (ResultSet rs = db.query(sql, params)) {
                return rs.next() ? Optional.of(fromRow(rs)) : Optional.empty();
            } catch (SQLException e) {
                throw new IllegalStateException("Could not load event registration", e);
            }
        }
    }

    private static EventRegistration fromRow(ResultSet rs) throws SQLException {
        EventRegistration registration = new EventRegistration();
        registration.setId(rs.getInt("id"));
        registration.setEventId(rs.getInt("event_id"));
        registration.setUserId(rs.getInt("user_id"));
        registration.setTicketCode(rs.getString("ticket_code"));
        registration.setPaymentMethod(rs.getString("payment_method"));
        registration.setPaymentReference(rs.getString("payment_reference"));
        registration.setAmountPaid(rs.getDouble("amount_paid"));
        registration.setRegisteredAt(rs.getTimestamp("registered_at").toLocalDateTime());
        Timestamp checkedInAt = rs.getTimestamp("checked_in_at");
        if (checkedInAt != null) {
            registration.setCheckedInAt(checkedInAt.toLocalDateTime());
        }
        int checkedInBy = rs.getInt("checked_in_by");
        if (!rs.wasNull()) {
            registration.setCheckedInBy(checkedInBy);
        }
        registration.setResidentName(rs.getString("resident_name"));
        registration.setResidentEmail(rs.getString("resident_email"));
        return registration;
    }
}
