package com.community.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.community.database.DatabaseConnection;
import com.community.model.payment.PaymentRecord;

// payments and refunds tables: the ledger behind the admin Payments page.
@Repository
public class PaymentRepository {
    private static final String SELECT_PAYMENT = "SELECT p.id, p.reference, p.method, p.amount, p.status, "
            + "p.purpose, p.description, p.payer_id, p.created_at, u.name AS payer_name, u.email AS payer_email, "
            + "f.reference AS refund_reference, f.reason AS refund_reason, f.refunded_at, a.name AS refunded_by "
            + "FROM payments p JOIN users u ON u.id = p.payer_id "
            + "LEFT JOIN refunds f ON f.payment_id = p.id "
            + "LEFT JOIN users a ON a.id = f.refunded_by ";

    private final DatabaseConnection db = DatabaseConnection.getInstance();

    // writes one payment attempt; reference is null for a failed one
    public void record(int payerId, String method, double amount, String status, String reference,
                       String purpose, String description) {
        synchronized (db) {
            try {
                db.execute("INSERT INTO payments (reference, method, amount, status, purpose, description, payer_id) "
                                + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                        reference, method, amount, status, purpose, description, payerId);
            } catch (SQLException e) {
                throw new IllegalStateException("Could not record payment", e);
            }
        }
    }

    public List<PaymentRecord> findAll() {
        List<PaymentRecord> result = new ArrayList<>();
        synchronized (db) {
            try (ResultSet rs = db.query(SELECT_PAYMENT + "ORDER BY p.created_at DESC, p.id DESC")) {
                while (rs.next()) {
                    result.add(fromRow(rs));
                }
            } catch (SQLException e) {
                throw new IllegalStateException("Could not load payments", e);
            }
        }
        return result;
    }

    public Optional<PaymentRecord> findById(int id) {
        synchronized (db) {
            try (ResultSet rs = db.query(SELECT_PAYMENT + "WHERE p.id = ?", id)) {
                return rs.next() ? Optional.of(fromRow(rs)) : Optional.empty();
            } catch (SQLException e) {
                throw new IllegalStateException("Could not load payment", e);
            }
        }
    }

    // One statement flips SUCCESS to REFUNDED and writes the refund row, so two admins
    // clicking Refund at once cannot refund the same payment twice. False if it was
    // not a SUCCESS payment any more.
    public boolean markRefunded(int paymentId, String refundReference, double amount, String reason, int adminId) {
        synchronized (db) {
            try (ResultSet rs = db.query("WITH p AS (UPDATE payments SET status = 'REFUNDED' "
                            + "WHERE id = ? AND status = 'SUCCESS' RETURNING id) "
                            + "INSERT INTO refunds (payment_id, reference, amount, reason, refunded_by) "
                            + "SELECT id, ?, ?, ?, ? FROM p RETURNING id",
                    paymentId, refundReference, amount, reason, adminId)) {
                return rs.next();
            } catch (SQLException e) {
                throw new IllegalStateException("Could not record refund", e);
            }
        }
    }

    private static PaymentRecord fromRow(ResultSet rs) throws SQLException {
        return new PaymentRecord(rs.getInt("id"), rs.getString("reference"), rs.getString("method"),
                rs.getDouble("amount"), rs.getString("status"), rs.getString("purpose"),
                rs.getString("description"), rs.getInt("payer_id"), rs.getString("payer_name"),
                rs.getString("payer_email"), rs.getObject("created_at", OffsetDateTime.class),
                rs.getString("refund_reference"), rs.getString("refund_reason"), rs.getString("refunded_by"),
                rs.getObject("refunded_at", OffsetDateTime.class));
    }
}
