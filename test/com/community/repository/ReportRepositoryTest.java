package com.community.repository;

import com.community.repository.ReportRepository.Decorator;
import com.community.repository.ReportRepository.Details;
import com.community.repository.ReportRepository.ReportRow;
import com.community.repository.ReportRepository.Subtype;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ReportRepositoryTest {
    private static final Details DETAILS = new Details("Road damage", "Near O'Brien's shop", 11,
            "Main St", new BigDecimal("30.0444"), new BigDecimal("31.2357"), 3);

    @AutoClose
    static EmbeddedPostgres postgres;

    @AutoClose
    Connection connection;

    private ReportRepository reports;

    @BeforeAll
    static void startPostgres() throws IOException {
        postgres = EmbeddedPostgres.builder().setServerConfig("listen_addresses", "127.0.0.1").start();
    }

    @BeforeEach
    void prepareDatabase() throws SQLException, IOException {
        connection = postgres.getPostgresDatabase().getConnection();
        try (var sql = connection.createStatement()) {
            // Each connection gets a fresh schema, even when a repository method commits.
            sql.execute("SET search_path TO pg_temp");
            sql.execute(Files.readString(Path.of("database/schema.sql")));
            sql.execute("""
                    INSERT INTO roles VALUES (1, 'Resident');
                    INSERT INTO users (id, name, email, password_hash, role_id) VALUES
                        (21, 'A', 'a@example.test', 'unused', 1),
                        (22, 'B', 'b@example.test', 'unused', 1);
                    INSERT INTO residents VALUES (21), (22);
                    INSERT INTO districts (id, name) OVERRIDING SYSTEM VALUE VALUES (11, 'East'), (12, 'West');
                    INSERT INTO issue_categories (id, name) OVERRIDING SYSTEM VALUE VALUES
                        (31, 'Pothole'), (32, 'Streetlight'), (33, 'Sidewalk'), (34, 'Accessibility');
                    INSERT INTO report_statuses (id, name) OVERRIDING SYSTEM VALUE VALUES (41, 'Pending'), (42, 'Approved');
                    """);
        }
        reports = new ReportRepository(connection);
    }

    @Test
    void createsEditsAndDeletesAReport() throws SQLException {
        int id = reports.create(DETAILS, 31, 41, 21);
        ReportRow original = reports.findById(id).orElseThrow();
        assertEquals(id, original.id());
        assertEquals(DETAILS, original.details());
        assertNotNull(original.createdAt());
        assertNotNull(original.updatedAt());

        Details edited = new Details("Revised", null, 12, null, null, null, 5);
        assertTrue(reports.update(id, edited));
        ReportRow updated = reports.findById(id).orElseThrow();
        assertEquals(edited, updated.details());
        assertEquals(31, updated.categoryId());
        assertEquals(41, updated.statusId());
        assertEquals(21, updated.reporterId());
        assertEquals(original.createdAt(), updated.createdAt());
        assertFalse(updated.updatedAt().isBefore(original.updatedAt()));

        assertTrue(reports.delete(id));
        assertTrue(reports.findById(id).isEmpty());
        assertFalse(reports.update(id, DETAILS));
        assertFalse(reports.updateStatus(id, 41, 42));
        assertFalse(reports.delete(id));
    }

    @Test
    void sortsNewestFirstWithIdAsTieBreakerAndFiltersByReporter() throws SQLException {
        int first = reports.create(DETAILS, 31, 41, 21);
        int second = reports.create(DETAILS, 31, 41, 22);
        int third = reports.create(DETAILS, 31, 41, 21);
        try (var sql = connection.prepareStatement("""
                UPDATE reports SET created_at = CASE WHEN id = ? THEN TIMESTAMPTZ '2025-01-01'
                    ELSE TIMESTAMPTZ '2025-01-02' END
                """)) {
            sql.setInt(1, third);
            sql.executeUpdate();
        }
        assertEquals(List.of(second, first, third), ids(reports.findAll()));
        assertEquals(List.of(first, third), ids(reports.findByReporterId(21)));
        assertTrue(reports.findByReporterId(99).isEmpty());
    }

    @Test
    void staleStatusChangeDoesNotOverwriteTheNewStatus() throws SQLException {
        int id = reports.create(DETAILS, 31, 41, 21);
        assertTrue(reports.updateStatus(id, 41, 42));
        assertFalse(reports.updateStatus(id, 41, 41));
        assertEquals(42, reports.findById(id).orElseThrow().statusId());
    }

    @Test
    void createsCompleteReportAndUpdatesOnlySuppliedSubtypeFields() throws SQLException {
        var depth = new BigDecimal("7.5");
        int id = reports.create(DETAILS, 31, 41, 21, Subtype.POTHOLE,
                Map.of("estimated_depth_cm", depth, "road_name", "Main"),
                List.of(new Decorator("NearSchool", null)));
        assertTrue(connection.getAutoCommit());
        assertEquals(DETAILS, reports.findById(id).orElseThrow().details());
        assertEquals(List.of(new Decorator("NearSchool", "{}")), reports.getDecoratorsByReportId(id));

        reports.saveSubtype(id, Subtype.POTHOLE, Map.of("road_name", "North"));
        var fields = reports.getSubtype(id, Subtype.POTHOLE).orElseThrow();
        assertEquals(depth, fields.get("estimated_depth_cm"));
        assertEquals("North", fields.get("road_name"));
        assertFalse(fields.containsKey("report_id"));
        assertTrue(reports.getSubtype(id, Subtype.SIDEWALK).isEmpty());
    }

    @Test
    void storesTypedFieldsForOtherSubtypes() throws SQLException {
        checkSubtype(32, Subtype.STREETLIGHT, Map.of("light_identifier", "L-3", "is_completely_out", false));
        checkSubtype(33, Subtype.SIDEWALK, Map.of("obstruction_type", "Tree", "affected_length_m", new BigDecimal("2.3")));
        checkSubtype(34, Subtype.ACCESSIBILITY, Map.of("accessibility_issue", "Steps", "wheelchair_accessible", false));
    }

    private void checkSubtype(int categoryId, Subtype subtype, Map<String, ?> fields) throws SQLException {
        int id = reports.create(DETAILS, categoryId, 41, 21);
        reports.saveSubtype(id, subtype, fields);
        assertEquals(fields, reports.getSubtype(id, subtype).orElseThrow());
    }

    @Test
    void rejectsEmptyOrInvalidSubtypeFields() throws SQLException {
        int id = reports.create(DETAILS, 31, 41, 21);
        assertThrows(IllegalArgumentException.class, () -> reports.saveSubtype(id, Subtype.POTHOLE, Map.of()));
        assertThrows(IllegalArgumentException.class,
                () -> reports.saveSubtype(id, Subtype.POTHOLE, Map.of("report_id", 9)));
        assertThrows(IllegalArgumentException.class,
                () -> reports.saveSubtype(id, Subtype.POTHOLE, Map.of("road name", "Main")));
        assertTrue(reports.getSubtype(id, Subtype.POTHOLE).isEmpty());
    }

    @Test
    void preservesDecoratorOrderAndRemovesAllInstancesOfOneType() throws SQLException {
        int id = reports.create(DETAILS, 31, 41, 21);
        int other = reports.create(DETAILS, 31, 41, 22);
        reports.addDecorator(id, "NearSchool", null);
        reports.addDecorator(id, "NearHospital", "{\"distance\": 50}");
        reports.addDecorator(id, "NearSchool", null);
        reports.addDecorator(other, "NearSchool", null);
        var school = new Decorator("NearSchool", "{}");
        var hospital = new Decorator("NearHospital", "{\"distance\": 50}");
        assertEquals(List.of(school, hospital, school), reports.getDecoratorsByReportId(id));
        assertTrue(reports.removeDecorator(id, "NearSchool"));
        assertFalse(reports.removeDecorator(id, "NearSchool"));
        assertEquals(List.of(hospital), reports.getDecoratorsByReportId(id));
        assertTrue(reports.removeAllDecorators(id));
        assertFalse(reports.removeAllDecorators(id));
        assertTrue(reports.getDecoratorsByReportId(id).isEmpty());
        assertEquals(List.of(school), reports.getDecoratorsByReportId(other));
    }

    @Test
    void roadMatchesNeedADistrictAndCannotOverrideMorePreciseLocations() throws SQLException {
        var street = Map.of("road_name", " Main   St ");
        var sameRoad = Map.of("road_name", "main st");
        var local = new Details("Near school", null, 11, "   ", null, null, 2);
        var otherDistrict = new Details("Near school", null, 12, null, null, null, 2);
        var differentAddress = new Details("Other block", null, 11, "72 Main St", null, null, 2);
        int first = reports.create(DETAILS, 31, 41, 21, Subtype.POTHOLE, street, List.of());
        int second = reports.create(local, 31, 41, 22, Subtype.POTHOLE, sameRoad, List.of());
        reports.create(otherDistrict, 31, 41, 22, Subtype.POTHOLE, sameRoad, List.of());
        reports.create(differentAddress, 31, 41, 22, Subtype.POTHOLE, sameRoad, List.of());
        reports.create(local, 31, 41, 22);
        assertEquals(List.of(new ReportRepository.DuplicateMatch(second, "ROAD", null)),
                reports.possibleDuplicates(first, 50).get(first));
    }

    @Test
    void openReportsMatchAcrossDistrictBoundariesAndIgnoreClosedReports() throws SQLException {
        var acrossBoundary = new Details("Nearby", null, 12, null,
                DETAILS.latitude(), DETAILS.longitude(), 3);
        try (var sql = connection.createStatement()) {
            sql.execute("INSERT INTO report_statuses (id, name) OVERRIDING SYSTEM VALUE VALUES "
                    + "(43, 'Assigned'), (44, 'In Progress'), (45, 'Resolved')");
        }
        int first = reports.create(DETAILS, 31, 43, 21);
        int other = reports.create(acrossBoundary, 31, 44, 22);
        reports.create(DETAILS, 31, 45, 22);
        assertEquals(List.of(new ReportRepository.DuplicateMatch(other, "PIN", 0)),
                reports.possibleDuplicates(null, 50).get(first));
        reports.addDuplicate(other, first);
        assertTrue(reports.possibleDuplicates(null, 50).isEmpty());
    }

    @Test
    void duplicateLinksAreDirectionalAndIdempotent() throws SQLException {
        int original = reports.create(DETAILS, 31, 41, 21);
        int first = reports.create(DETAILS, 31, 41, 22);
        int second = reports.create(DETAILS, 31, 41, 22);
        assertThrows(IllegalArgumentException.class, () -> reports.addDuplicate(original, original));
        assertTrue(reports.addDuplicate(original, second));
        assertTrue(reports.addDuplicate(original, first));
        assertFalse(reports.addDuplicate(original, first));
        assertEquals(List.of(first, second), ids(reports.getDuplicates(original)));
        assertTrue(reports.getDuplicates(first).isEmpty());
        assertTrue(reports.removeDuplicate(original, first));
        assertFalse(reports.removeDuplicate(original, first));
        assertEquals(List.of(second), ids(reports.getDuplicates(original)));
        assertTrue(reports.findById(first).isPresent());
    }

    @Test
    void invalidDecoratorRollsBackTheEntireReport() throws SQLException {
        var error = assertThrows(SQLException.class, () ->
                reports.create(DETAILS, 31, 41, 21, Subtype.POTHOLE, Map.of("road_name", "Main"),
                        List.of(new Decorator("NearSchool", null), new Decorator("PhotoEvidence", "{"))));
        assertEquals("22P02", error.getSQLState()); // Invalid JSON
        assertTrue(connection.getAutoCommit());
        assertTrue(reports.findAll().isEmpty());
    }

    @Test
    void invalidSubtypeRollsBackEvenWithoutASqlError() throws SQLException {
        assertThrows(IllegalArgumentException.class, () ->
                reports.create(DETAILS, 31, 41, 21, Subtype.POTHOLE, Map.of(), List.of()));
        assertTrue(connection.getAutoCommit());
        assertTrue(reports.findAll().isEmpty());
    }

    @Test
    void callerCanRollBackACompleteReport() throws SQLException {
        connection.setAutoCommit(false);
        int id = reports.create(DETAILS, 31, 41, 21, Subtype.POTHOLE, Map.of("road_name", "Main"),
                List.of(new Decorator("NearSchool", null)));
        assertFalse(connection.getAutoCommit());
        assertTrue(reports.findById(id).isPresent());
        connection.rollback();
        assertTrue(reports.findById(id).isEmpty());
        assertTrue(reports.getSubtype(id, Subtype.POTHOLE).isEmpty());
        assertTrue(reports.getDecoratorsByReportId(id).isEmpty());
    }

    @Test
    void deletingAReportRequiresRemovingLinkedRecordsFirst() throws SQLException {
        int id = reports.create(DETAILS, 31, 41, 21);
        reports.addDecorator(id, "NearSchool", null);
        SQLException error = assertThrows(SQLException.class, () -> reports.delete(id));
        assertEquals("23503", error.getSQLState()); // Foreign key violation
        assertTrue(reports.findById(id).isPresent());
        assertTrue(reports.removeAllDecorators(id));
        assertTrue(reports.delete(id));
    }

    @Test
    void rejectsOutOfRangeSeverityAndUnknownReporter() throws SQLException {
        Details invalid = new Details("Bad severity", null, 11, null, null, null, 6);
        SQLException severity = assertThrows(SQLException.class, () -> reports.create(invalid, 31, 41, 21));
        assertEquals("23514", severity.getSQLState()); // Check constraint violation
        SQLException reporter = assertThrows(SQLException.class, () -> reports.create(DETAILS, 31, 41, 99));
        assertEquals("23503", reporter.getSQLState());
        assertTrue(reports.findAll().isEmpty());
    }

    private static List<Integer> ids(List<ReportRow> rows) {
        return rows.stream().map(ReportRow::id).toList();
    }
}
