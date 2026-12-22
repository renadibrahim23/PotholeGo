package com.community.controller;

import com.community.model.lookup.District;
import com.community.model.lookup.Role;
import com.community.model.user.Admin;
import com.community.model.user.Resident;
import com.community.model.user.User;
import com.community.proxy.LocationSearch;
import com.community.repository.DistrictRepository;
import com.community.repository.UserRepository;
import com.community.strategy.notification.NotificationSender;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

class ReportControllerTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String REPORT = """
            {"type":"POTHOLE","details":{"title":"Main Street","districtId":11,"severity":3},
             "fields":{"estimated_depth_cm":12.5},"decorators":["NEAR_SCHOOL"],
             "photoUrl":"https://example.test/road.jpg"}
            """;

    @AutoClose
    static EmbeddedPostgres postgres;

    private final NotificationSender notifications = mock(NotificationSender.class);
    private final LocationSearch provider = mock(LocationSearch.class);
    private final Resident owner = new Resident();
    private final Resident volunteer = new Resident();
    private MockMvc mvc;

    @BeforeAll
    static void startDatabase() throws Exception {
        postgres = EmbeddedPostgres.builder().setServerConfig("listen_addresses", "127.0.0.1").start();
        try (var connection = postgres.getPostgresDatabase().getConnection();
             var sql = connection.createStatement()) {
            sql.execute(Files.readString(Path.of("database/schema.sql")));
            sql.execute("""
                    INSERT INTO roles VALUES (1, 'Resident');
                    INSERT INTO users VALUES (1, 'A', 'a@example.test', 'unused', 1),
                        (2, 'B', 'b@example.test', 'unused', 1), (4, 'C', 'c@example.test', 'unused', 1);
                    INSERT INTO residents VALUES (1), (2), (4);
                    INSERT INTO volunteers (user_id) VALUES (2), (4);
                    INSERT INTO districts (id, name) OVERRIDING SYSTEM VALUE VALUES (11, 'East');
                    INSERT INTO issue_categories (id, name, base_severity) OVERRIDING SYSTEM VALUE VALUES (31, 'Pothole', 3);
                    INSERT INTO report_statuses (id, name) OVERRIDING SYSTEM VALUE VALUES (41, 'Pending');
                    """);
        }
    }

    @BeforeEach
    void setup() throws Exception {
        var db = postgres.getPostgresDatabase();
        try (var connection = db.getConnection(); var sql = connection.createStatement()) {
            sql.execute("TRUNCATE reports CASCADE");
        }
        var users = mock(UserRepository.class);
        register(users, owner, 1, Role.RESIDENT);
        register(users, volunteer, 2, Role.RESIDENT);
        register(users, new Admin(), 3, Role.ADMIN);
        register(users, new Resident(), 4, Role.RESIDENT);
        var districts = mock(DistrictRepository.class);
        when(districts.existsById(11)).thenReturn(true);
        when(districts.findAll()).thenReturn(List.of(new District(11, "East")));
        var controller = new ReportController(users, districts, notifications, db::getConnection, provider);
        mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new ApiExceptionHandler()).build();
    }

    private static void register(UserRepository users, User user, int id, String role) {
        user.setId(id);
        user.setRole(new Role(id, role));
        when(users.findById(id)).thenReturn(Optional.of(user));
    }

    private JsonNode call(MockHttpServletRequestBuilder request, int user, int expected) throws Exception {
        if (user != 0) request.sessionAttr("userId", user);
        var response = mvc.perform(request.contentType("application/json")).andReturn().getResponse();
        String body = response.getContentAsString();
        assertEquals(expected, response.getStatus(), body);
        return JSON.readTree(body.isBlank() ? "null" : body);
    }

    private int create(int user) throws Exception {
        var report = call(post("/api/reports").content(REPORT), user, 201);
        assertEquals("Pending", report.get("status").asString());
        assertEquals(user, report.get("reporterId").asInt());
        return report.get("id").asInt();
    }

    private MockHttpServletRequestBuilder locations(String query) {
        return get("/api/reports/locations").param("q", query).param("lat", "30.056").param("lon", "31.34");
    }

    @Test
    void residentsShareSearchResultsButAccessIsCheckedOnEveryRequest() throws Exception {
        when(provider.search("City Stars", 30.056, 31.34))
                .thenReturn(List.of(new LocationSearch.Place("City Stars, Cairo", 30.073, 31.346)));
        var results = call(locations("  City   Stars "), 1, 200);
        assertEquals("City Stars, Cairo", results.get(0).get("address").asString());
        assertEquals(30.073, results.get(0).get("latitude").asDouble());
        assertEquals(31.346, results.get(0).get("longitude").asDouble());
        assertEquals(results, call(locations("city stars"), 2, 200));
        call(locations("city stars"), 0, 401);
        call(locations("city stars"), 3, 403);
        verify(provider).search("City Stars", 30.056, 31.34);
        verifyNoMoreInteractions(provider);
    }

    @Test
    void invalidSearchesNeverReachPhoton() throws Exception {
        call(locations("  "), 1, 400);
        call(locations("X".repeat(257)), 1, 400);
        call(get("/api/reports/locations?q=test&lat=NaN&lon=31"), 1, 400);
        call(get("/api/reports/locations?q=test&lat=30&lon=181"), 1, 400);
        verifyNoInteractions(provider);
    }

    @Test
    void searchRetriesImmediatelyAfterProviderFailure() throws Exception {
        when(provider.search("Station", 30.056, 31.34))
                .thenThrow(new IOException("Unavailable")).thenReturn(List.of());
        call(locations("Station"), 1, 502);
        assertTrue(call(locations("Station"), 1, 200).isEmpty());
        assertTrue(call(locations("Station"), 1, 200).isEmpty());
        verify(provider, times(2)).search("Station", 30.056, 31.34);
    }

    @Test
    void ownerCanCreateReadEditAndDelete() throws Exception {
        int id = create(1);
        String path = "/api/reports/" + id;
        var view = call(get(path), 1, 200);
        assertEquals(id, view.get("id").asInt());
        assertEquals(12.5, view.get("fields").get("estimated_depth_cm").asDouble());
        assertEquals("https://example.test/road.jpg", view.get("photoUrl").asString());
        assertEquals(86, view.get("urgencyScore").asInt());
        assertEquals(3, view.get("details").get("severity").asInt());
        String edit = REPORT.replace("Main Street", "New road").replace("NEAR_SCHOOL", "NEAR_HOSPITAL")
                .replace("\"estimated_depth_cm\":12.5", "\"road_name\":\"New road\"");
        call(put(path).content(edit), 1, 200);
        var updated = call(get(path), 1, 200);
        assertEquals("New road", updated.get("details").get("title").asString());
        assertFalse(updated.get("fields").has("estimated_depth_cm"));
        assertEquals("New road", updated.get("fields").get("road_name").asString());
        assertEquals(76, updated.get("urgencyScore").asInt());
        call(delete(path), 1, 204);
        call(get(path), 1, 404);
    }

    @Test
    void residentCanUploadReplaceAndClearPhotoAndMapPin() throws Exception {
        String first = jpeg(40);
        String second = jpeg(60);
        String original = REPORT.replace("https://example.test/road.jpg", first)
                .replace("\"severity\":3", "\"severity\":3,\"latitude\":30.056123,\"longitude\":31.341234");
        int id = call(post("/api/reports").content(original), 1, 201).get("id").asInt();
        String path = "/api/reports/" + id;
        var saved = call(get(path), 3, 200);
        assertEquals(first, saved.get("photoUrl").asString());
        assertEquals(30.056123, saved.get("details").get("latitude").asDouble());
        assertEquals(31.341234, saved.get("details").get("longitude").asDouble());
        assertFalse(call(get("/api/reports/me"), 1, 200).get(0).has("photoUrl"));
        call(get(path), 2, 403);

        String edited = original.replace(first, second).replace("30.056123", "30.076543");
        call(put(path).content(edited), 1, 200);
        var updated = call(get(path), 1, 200);
        assertEquals(second, updated.get("photoUrl").asString());
        assertEquals(30.076543, updated.get("details").get("latitude").asDouble());

        call(put(path).content(REPORT.replace("\"https://example.test/road.jpg\"", "null")), 1, 200);
        var cleared = call(get(path), 1, 200);
        assertTrue(cleared.get("photoUrl").isNull());
        assertTrue(cleared.get("details").get("latitude").isNull());
        assertTrue(cleared.get("details").get("longitude").isNull());
        assertEquals(1, cleared.get("decorators").size());
    }

    private static String jpeg(int width) throws Exception {
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, 30, BufferedImage.TYPE_INT_RGB), "jpeg", bytes);
        return "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(bytes.toByteArray());
    }

    @Test
    void rejectsInvalidPhotosAndCoordinates() throws Exception {
        for (String photo : List.of("data:text/html;base64,QQ==", "data:image/jpeg;base64,QQ==",
                "data:image/jpeg;base64,invalid!", jpeg(1281), "data:image/jpeg;base64," + "A".repeat(1_400_000))) {
            call(post("/api/reports").content(REPORT.replace("https://example.test/road.jpg", photo)), 1, 400);
        }
        for (String pin : List.of("\"latitude\":30", "\"latitude\":91,\"longitude\":31", "\"latitude\":30,\"longitude\":181")) {
            call(post("/api/reports").content(REPORT.replace("\"severity\":3", "\"severity\":3," + pin)), 1, 400);
        }
        assertTrue(call(get("/api/reports/me"), 1, 200).isEmpty());
    }

    @Test
    void enforcesSessionRolesAndOwnership() throws Exception {
        call(post("/api/reports").content(REPORT), 0, 401);
        call(post("/api/reports").content(REPORT), 3, 403);
        int id = create(1);
        create(2);
        String path = "/api/reports/" + id;
        call(get(path), 2, 403);
        call(put(path).content(REPORT), 2, 403);
        call(delete(path), 2, 403);
        call(patch("/api/admin/reports/" + id + "/assign"), 1, 403);
        call(get("/api/admin/reports"), 1, 403);
        assertEquals(1, call(get("/api/reports/me"), 1, 200).size());
        assertEquals(2, call(get("/api/admin/reports"), 3, 200).size());
        call(get("/api/reports/options"), 1, 200);
    }

    @Test
    void followsTheStateMachineAndOnlyNotifiesOnSuccess() throws Exception {
        int id = create(1);
        String path = "/api/admin/reports/" + id + "/";
        call(patch(path + "resolve"), 3, 409);
        verifyNoInteractions(notifications);
        call(patch(path + "assign").content("{\"volunteerId\":2}"), 3, 200);
        call(put("/api/reports/" + id).content(REPORT), 1, 409);
        call(delete("/api/reports/" + id), 1, 409);
        call(patch(path + "reject"), 3, 409);
        call(patch(path + "start"), 3, 200);
        call(patch(path + "assign").content("{\"volunteerId\":4}"), 3, 409);
        call(patch(path + "unassign").content("{\"volunteerId\":2}"), 3, 409);
        call(patch(path + "resolve"), 3, 200);
        assertEquals("resolved", assignmentStatus(id));
        call(patch(path + "reopen"), 3, 200);
        assertEquals("in_progress", assignmentStatus(id));
        assertEquals("In Progress", call(get("/api/reports/" + id), 1, 200).get("status").asString());
        verify(notifications, times(4)).send(eq(owner), anyString());
        verify(notifications).send(eq(owner), contains("Resolved"));

        String second = "/api/admin/reports/" + create(1) + "/";
        call(patch(second + "reject"), 3, 200);
        call(patch(second + "reopen"), 3, 409);
        call(patch(second + "assign").content("{\"volunteerId\":2}"), 3, 409);
        call(delete("/api/reports/" + id), 3, 409);
    }

    private String assignmentStatus(int reportId) throws Exception {
        try (var connection = postgres.getPostgresDatabase().getConnection();
             var query = connection.prepareStatement("SELECT status FROM report_volunteers WHERE report_id = ?")) {
            query.setInt(1, reportId);
            try (var rows = query.executeQuery()) {
                assertTrue(rows.next());
                return rows.getString(1);
            }
        }
    }

    @Test
    void assignsOnlyRegisteredVolunteersAndKeepsTeamsPrivate() throws Exception {
        int id = create(1);
        String path = "/api/admin/reports/" + id + "/assign";
        String body = "{\"volunteerId\":2}";
        call(patch(path).content(body), 0, 401);
        call(patch(path).content(body), 1, 403);
        call(patch(path), 3, 400);
        call(patch(path).content("{}"), 3, 400);
        call(patch(path).content("{\"volunteerId\":1}"), 3, 404);
        call(patch(path).content("{\"volunteerId\":99}"), 3, 404);
        assertEquals("Pending", call(get("/api/reports/" + id), 1, 200).get("status").asString());
        verifyNoInteractions(notifications);

        var assigned = call(patch(path).content(body), 3, 200);
        assertEquals("Assigned", assigned.get("status").asString());
        assertEquals(2, assigned.get("assignedVolunteerIds").get(0).asInt());
        assertEquals("assigned", assignmentStatus(id));
        call(patch(path).content(body), 3, 409);
        verify(notifications).send(eq(volunteer), contains("assigned to report #" + id));
        verify(notifications).send(eq(owner), contains("Assigned"));
        verifyNoMoreInteractions(notifications);

        var all = call(get("/api/admin/reports"), 3, 200);
        assertEquals(2, all.get(0).get("assignedVolunteerIds").get(0).asInt());
        assertTrue(call(get("/api/reports/" + id), 1, 200).get("assignedVolunteerIds").isEmpty());
        var mine = call(get("/api/volunteers/me/reports"), 2, 200);
        assertEquals(id, mine.get(0).get("id").asInt());
        assertFalse(mine.get(0).has("reporterId"));
        assertTrue(call(get("/api/volunteers/me/reports"), 4, 200).isEmpty());
        call(get("/api/volunteers/me/reports"), 0, 401);
    }

    @Test
    void removingOnlyTheLastVolunteerReturnsTheReportToPending() throws Exception {
        int id = create(1);
        String path = "/api/admin/reports/" + id + "/";
        String first = "{\"volunteerId\":2}";
        String second = "{\"volunteerId\":4}";
        call(patch(path + "assign").content(first), 3, 200);
        var both = call(patch(path + "assign").content(second), 3, 200);
        assertEquals(2, both.get("assignedVolunteerIds").size());
        call(patch(path + "unassign").content(first), 2, 403);
        var remaining = call(patch(path + "unassign").content(first), 3, 200);
        assertEquals("Assigned", remaining.get("status").asString());
        assertEquals(4, remaining.get("assignedVolunteerIds").get(0).asInt());
        assertTrue(call(get("/api/volunteers/me/reports"), 2, 200).isEmpty());
        call(patch(path + "unassign").content(first), 3, 404);
        var removed = call(patch(path + "unassign").content(second), 3, 200);
        assertEquals("Pending", removed.get("status").asString());
        assertTrue(removed.get("assignedVolunteerIds").isEmpty());
        verify(notifications, times(2)).send(eq(owner), anyString());
        call(delete("/api/reports/" + id), 1, 204);
    }

    @Test
    void validatesFieldsAndRollsBackAnInvalidEdit() throws Exception {
        for (String bad : List.of(REPORT.replace("estimated_depth_cm", "report_id"),
                REPORT.replace("12.5", "-1"), REPORT.replace("12.5", "\"abc\""),
                REPORT.replace("\"severity\":3", "\"severity\":6"), REPORT.replace("11", "42"))) {
            call(post("/api/reports").content(bad), 1, 400);
        }
        assertTrue(call(get("/api/reports/me"), 1, 200).isEmpty());
        int id = create(1);
        String edit = REPORT.replace("Main Street", "Changed").replace("NEAR_SCHOOL", "PHOTO_EVIDENCE")
                .replace("https://example.test/road.jpg", "");
        call(put("/api/reports/" + id).content(edit), 1, 400);
        var original = call(get("/api/reports/" + id), 1, 200);
        assertEquals("Main Street", original.get("details").get("title").asString());
        assertEquals(86, original.get("urgencyScore").asInt());
    }

    @Test
    void otherReportTypesUseTheirOwnFieldsAndScores() throws Exception {
        checkType("SIDEWALK", "\"affected_length_m\":3.5", 29);
        checkType("STREETLIGHT", "\"is_completely_out\":true", 46);
        checkType("ACCESSIBILITY", "\"wheelchair_accessible\":false", 81);
    }

    private void checkType(String type, String fields, int expectedScore) throws Exception {
        String body = REPORT.replace("POTHOLE", type).replace("\"estimated_depth_cm\":12.5", fields);
        int id = call(post("/api/reports").content(body), 1, 201).get("id").asInt();
        var view = call(get("/api/reports/" + id).param("strategy", "ACCESSIBILITY"), 1, 200);
        assertEquals(type, view.get("type").asString());
        assertEquals(expectedScore, view.get("urgencyScore").asInt());
        call(put("/api/reports/" + id).content(REPORT), 1, 400);
    }

    @Test
    void linkedVolunteerWorkPreventsDeletionWithoutLosingReportDetails() throws Exception {
        int id = create(1);
        call(patch("/api/admin/reports/" + id + "/assign").content("{\"volunteerId\":2}"), 3, 200);
        call(delete("/api/reports/" + id), 3, 409);
        var report = call(get("/api/reports/" + id), 1, 200);
        assertEquals(12.5, report.get("fields").get("estimated_depth_cm").asDouble());
        assertEquals(2, report.get("decorators").size());
    }

    @Test
    void flagsNearbyOpenReportsPrivatelyAndCountsOnlyConfirmedLinks() throws Exception {
        int first = submitLocated(1, "\"latitude\":30,\"longitude\":31");
        int near = submitLocated(2, "\"latitude\":30,\"longitude\":31.0005");
        submitLocated(2, "\"latitude\":30,\"longitude\":31.00053"); // about 51 m from the first pin
        String different = REPORT.replace("POTHOLE", "SIDEWALK").replace("estimated_depth_cm", "affected_length_m")
                .replace("\"severity\":3", "\"severity\":3,\"latitude\":30,\"longitude\":31");
        call(post("/api/reports").content(different), 1, 201);
        String path = "/api/reports/" + first;
        var matches = call(get(path), 3, 200).get("possibleDuplicates");
        assertEquals(1, matches.size());
        assertEquals(near, matches.get(0).get("id").asInt());
        assertEquals("PIN", matches.get(0).get("reason").asString());
        assertEquals(48, matches.get(0).get("distanceMeters").asInt());
        assertEquals(1, call(get("/api/admin/reports"), 3, 200).get(3).get("possibleDuplicates").size());
        assertTrue(call(get(path), 1, 200).get("possibleDuplicates").isEmpty());
        assertEquals(43, call(get(path).param("strategy", "REPORT_COUNT"), 3, 200).get("urgencyScore").asInt());

        String links = "/api/admin/reports/" + first + "/duplicates";
        String confirm = "{\"duplicateId\":" + near + ",\"confirmMatch\":true}";
        call(post(links).content(confirm), 1, 403);
        call(post(links).content(confirm), 3, 204);
        var linked = call(get(path).param("strategy", "REPORT_COUNT"), 3, 200);
        assertEquals(53, linked.get("urgencyScore").asInt());
        assertEquals(near, linked.get("duplicateIds").get(0).asInt());
        assertTrue(linked.get("possibleDuplicates").isEmpty());
        var other = call(get("/api/reports/" + near), 3, 200);
        assertEquals(first, other.get("originalIds").get(0).asInt());
        assertEquals(1, other.get("possibleDuplicates").size());
        assertTrue(call(get("/api/reports/" + near), 2, 200).get("originalIds").isEmpty());
        call(delete(links + "/" + near), 3, 204);
        assertEquals(1, call(get(path), 3, 200).get("possibleDuplicates").size());
    }

    private int submitLocated(int user, String location) throws Exception {
        String body = REPORT.replace("\"severity\":3", "\"severity\":3," + location);
        return call(post("/api/reports").content(body), user, 201).get("id").asInt();
    }

    @Test
    void locationEditsAndClosedReportsInvalidateSuggestions() throws Exception {
        int first = submitLocated(1, "\"latitude\":30,\"longitude\":31,\"address\":\"City Stars\"");
        int other = submitLocated(2, "\"address\":\"  CITY   stars  \"");
        String path = "/api/reports/" + first;
        var match = call(get(path), 3, 200).get("possibleDuplicates").get(0);
        assertEquals("ADDRESS", match.get("reason").asString());
        assertEquals(other, match.get("id").asInt());
        String edit = REPORT.replace("\"severity\":3", "\"severity\":3,\"address\":\"City Stars\",\"latitude\":30.01,\"longitude\":31");
        call(put("/api/reports/" + other).content(edit), 2, 200);
        assertTrue(call(get(path), 3, 200).get("possibleDuplicates").isEmpty());
        call(post("/api/admin/reports/" + first + "/duplicates")
                .content("{\"duplicateId\":" + other + ",\"confirmMatch\":true}"), 3, 409);
        call(put("/api/reports/" + other).content(edit.replace("30.01", "30")), 2, 200);
        assertEquals(1, call(get(path), 3, 200).get("possibleDuplicates").size());
        call(patch("/api/admin/reports/" + other + "/reject"), 3, 200);
        assertTrue(call(get(path), 3, 200).get("possibleDuplicates").isEmpty());
    }

    @Test
    void duplicateLinksAreAdminOnlyAndAffectReportCountScore() throws Exception {
        int id = create(1);
        int other = create(2);
        String links = "/api/admin/reports/" + id + "/duplicates";
        String body = "{\"duplicateId\":" + other + "}";
        call(post(links).content(body), 1, 403);
        call(post(links).content("{\"duplicateId\":" + id + "}"), 3, 400);
        call(post(links).content(body), 3, 204);
        var adminView = call(get("/api/reports/" + id).param("strategy", "REPORT_COUNT"), 3, 200);
        assertEquals(other, adminView.get("duplicateIds").get(0).asInt());
        assertEquals(53, adminView.get("urgencyScore").asInt());
        assertTrue(call(get("/api/reports/" + id), 1, 200).get("duplicateIds").isEmpty());
        call(delete(links + "/" + other), 3, 204);
        call(post(links).content(body), 3, 204);
        call(delete("/api/reports/" + other), 2, 204);
        assertTrue(call(get("/api/reports/" + id), 3, 200).get("duplicateIds").isEmpty());
    }
}
