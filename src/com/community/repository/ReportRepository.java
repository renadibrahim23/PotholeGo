package com.community.repository;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;
import java.util.Objects;
import java.util.Optional;

/** JDBC access to reports and their related records. The caller owns the connection. */
public final class ReportRepository {
    private final Connection connection;

    public ReportRepository(Connection connection) {
        this.connection = Objects.requireNonNull(connection);
    }

    // Store the original description and severity before applying any decorators.
    public record Details(String title, String description, int districtId,
                          String address, BigDecimal latitude, BigDecimal longitude,
                          int severity) {}

    public record ReportRow(int id, Details details, int categoryId, int statusId,
                            int reporterId, OffsetDateTime createdAt, OffsetDateTime updatedAt) {}

    // The service supplies the initial status and authenticated resident's ID.
    public int create(Details details, int categoryId, int initialStatusId, int reporterId)
            throws SQLException {
        String sql = """
                INSERT INTO reports (title, description, district_id, address, latitude,
                    longitude, severity, category_id, status_id, reporter_id, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """;
        try (PreparedStatement ps = connection.prepareStatement(sql, new String[]{"id"})) {
            bindDetails(ps, details);
            ps.setInt(8, categoryId);
            ps.setInt(9, initialStatusId);
            ps.setInt(10, reporterId);
            if (ps.executeUpdate() != 1) {
                throw new SQLException("Expected one report to be inserted");
            }
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Database did not return a report ID");
                }
                return keys.getInt(1);
            }
        }
    }

    public Optional<ReportRow> findById(int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("SELECT * FROM reports WHERE id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        }
    }

    public List<ReportRow> findAll() throws SQLException {
        return listReports(null);
    }

    public List<ReportRow> findByReporterId(int reporterId) throws SQLException {
        return listReports(reporterId);
    }

    private List<ReportRow> listReports(Integer reporterId) throws SQLException {
        String sql = "SELECT * FROM reports"
                + (reporterId == null ? "" : " WHERE reporter_id = ?")
                + " ORDER BY created_at DESC, id DESC";
        return queryReports(sql, reporterId);
    }

    private List<ReportRow> queryReports(String sql, Integer id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            if (id != null) {
                ps.setInt(1, id);
            }
            try (ResultSet rs = ps.executeQuery()) {
                List<ReportRow> rows = new ArrayList<>();
                while (rs.next()) {
                    rows.add(mapRow(rs));
                }
                return rows;
            }
        }
    }

    // Preserve the report's subtype, owner, creation time and current workflow state.
    public boolean update(int id, Details details) throws SQLException {
        String sql = """
                UPDATE reports SET title = ?, description = ?, district_id = ?, address = ?,
                    latitude = ?, longitude = ?, severity = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """;
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            bindDetails(ps, details);
            ps.setInt(8, id);
            return ps.executeUpdate() == 1;
        }
    }

    // Validate the transition using ReportState first. False means missing or stale.
    public boolean updateStatus(int id, int expectedStatusId, int newStatusId) throws SQLException {
        String sql = """
                UPDATE reports SET status_id = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ? AND status_id = ?
                """;
        return execute(sql, newStatusId, id, expectedStatusId);
    }

    // Related rows must be handled by foreign keys or by the caller in the same transaction.
    public boolean delete(int id) throws SQLException {
        return execute("DELETE FROM reports WHERE id = ?", id);
    }

    public enum Subtype {
        POTHOLE("pothole_reports"), ACCESSIBILITY("accessibility_reports"),
        SIDEWALK("sidewalk_reports"), STREETLIGHT("streetlight_reports");

        private final String table;

        Subtype(String table) {
            this.table = table;
        }
    }

    public record Decorator(String type, String configuration) {}

    // Save a complete new report. Join an existing transaction if the service started one.
    public int create(Details details, int categoryId, int initialStatusId, int reporterId,
                      Subtype subtype, Map<String, ?> fields, List<Decorator> decorators)
            throws SQLException {
        boolean ownTransaction = connection.getAutoCommit();
        if (ownTransaction) connection.setAutoCommit(false);
        try {
            int id = create(details, categoryId, initialStatusId, reporterId);
            saveSubtype(id, subtype, fields);
            for (Decorator decorator : decorators) {
                addDecorator(id, decorator.type(), decorator.configuration());
            }
            if (ownTransaction) connection.commit();
            return id;
        } catch (SQLException | RuntimeException e) {
            if (ownTransaction) connection.rollback();
            throw e;
        } finally {
            if (ownTransaction) connection.setAutoCommit(true);
        }
    }

    // Use the subtype's database column names. The repository supplies report_id.
    public void saveSubtype(int reportId, Subtype subtype, Map<String, ?> fields) throws SQLException {
        List<String> columns = new ArrayList<>(fields.keySet());
        if (columns.isEmpty()) throw new IllegalArgumentException("Missing subtype details");

        StringJoiner updates = new StringJoiner(", ");
        for (String column : columns) {
            if (!column.matches("[a-z][a-z0-9_]*") || column.equals("report_id")) {
                throw new IllegalArgumentException("Invalid subtype column: " + column);
            }
            updates.add(column + " = EXCLUDED." + column);
        }
        String sql = "INSERT INTO " + subtype.table + " (report_id, " + String.join(", ", columns)
                + ") VALUES (?" + ", ?".repeat(columns.size()) + ") "
                + "ON CONFLICT (report_id) DO UPDATE SET " + updates;
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, reportId);
            int index = 2;
            for (String column : columns) ps.setObject(index++, fields.get(column));
            ps.executeUpdate();
        }
    }

    public Optional<Map<String, Object>> getSubtype(int reportId, Subtype subtype) throws SQLException {
        String sql = "SELECT * FROM " + subtype.table + " WHERE report_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, reportId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                Map<String, Object> fields = new LinkedHashMap<>();
                var meta = rs.getMetaData();
                for (int i = 1; i <= meta.getColumnCount(); i++) {
                    String name = meta.getColumnName(i);
                    if (!name.equals("report_id")) fields.put(name, rs.getObject(i));
                }
                return Optional.of(fields);
            }
        }
    }

    // Pass a JSON string, or null for a decorator with no configuration.
    public void addDecorator(int reportId, String type, String configuration) throws SQLException {
        execute("""
                INSERT INTO report_decorators (report_id, decorator_type, configuration, created_at)
                VALUES (?, ?, CAST(? AS jsonb), CURRENT_TIMESTAMP)
                """, reportId, type, configuration == null ? "{}" : configuration);
    }

    public List<Decorator> getDecoratorsByReportId(int reportId) throws SQLException {
        String sql = "SELECT decorator_type, configuration FROM report_decorators WHERE report_id = ? ORDER BY id";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, reportId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Decorator> result = new ArrayList<>();
                while (rs.next()) result.add(new Decorator(rs.getString(1), rs.getString(2)));
                return result;
            }
        }
    }

    // Remove all instances of this type from the report.
    public boolean removeDecorator(int reportId, String type) throws SQLException {
        return execute("DELETE FROM report_decorators WHERE report_id = ? AND decorator_type = ?",
                reportId, type);
    }

    public boolean removeAllDecorators(int reportId) throws SQLException {
        return execute("DELETE FROM report_decorators WHERE report_id = ?", reportId);
    }

    public boolean addDuplicate(int originalId, int duplicateId) throws SQLException {
        if (originalId == duplicateId) throw new IllegalArgumentException("A report cannot duplicate itself");
        return execute("INSERT INTO report_duplicates (report_id, duplicate_report_id) VALUES (?, ?) "
                + "ON CONFLICT DO NOTHING", originalId, duplicateId);
    }

    public List<ReportRow> getDuplicates(int originalId) throws SQLException {
        String sql = """
                SELECT r.* FROM reports r JOIN report_duplicates d ON r.id = d.duplicate_report_id
                WHERE d.report_id = ? ORDER BY r.id
                """;
        return queryReports(sql, originalId);
    }

    public boolean removeDuplicate(int originalId, int duplicateId) throws SQLException {
        return execute("DELETE FROM report_duplicates WHERE report_id = ? AND duplicate_report_id = ?",
                originalId, duplicateId);
    }

    private boolean execute(String sql, Object... values) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) ps.setObject(i + 1, values[i]);
            return ps.executeUpdate() > 0;
        }
    }

    private static void bindDetails(PreparedStatement ps, Details d) throws SQLException {
        ps.setString(1, d.title());
        ps.setString(2, d.description());
        ps.setInt(3, d.districtId());
        ps.setString(4, d.address());
        ps.setBigDecimal(5, d.latitude());
        ps.setBigDecimal(6, d.longitude());
        ps.setInt(7, d.severity());
    }

    private static ReportRow mapRow(ResultSet rs) throws SQLException {
        Details details = new Details(rs.getString("title"), rs.getString("description"),
                rs.getInt("district_id"), rs.getString("address"),
                rs.getBigDecimal("latitude"), rs.getBigDecimal("longitude"), rs.getInt("severity"));
        return new ReportRow(rs.getInt("id"), details, rs.getInt("category_id"),
                rs.getInt("status_id"), rs.getInt("reporter_id"),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("updated_at", OffsetDateTime.class));
    }
}
