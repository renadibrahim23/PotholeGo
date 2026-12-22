package com.community.controller;

import com.community.database.DatabaseConnection;
import com.community.factories.report.ReportCreator;
import com.community.model.lookup.District;
import com.community.model.lookup.IssueCategory;
import com.community.model.lookup.ReportStatus;
import com.community.model.lookup.Role;
import com.community.model.report.Report;
import com.community.model.report.decorator.*;
import com.community.model.user.Resident;
import com.community.model.user.User;
import com.community.observer.ReportPublisher;
import com.community.observer.ReportSubscriber;
import com.community.proxy.LocationSearch;
import com.community.proxy.LocationSearchProxy;
import com.community.proxy.PhotonLocationSearch;
import com.community.repository.DistrictRepository;
import com.community.repository.ReportRepository;
import com.community.repository.ReportRepository.*;
import com.community.repository.UserRepository;
import com.community.state.Report.*;
import com.community.strategy.notification.NotificationSender;
import com.community.strategy.urgency.AccessibilityStrategy;
import com.community.strategy.urgency.ReportCountStrategy;
import com.community.strategy.urgency.SafetyFirstStrategy;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.*;

import static org.springframework.http.HttpStatus.*;

@RestController
@RequestMapping("/api")
public class ReportController {
    private final UserRepository users;
    private final DistrictRepository districts;
    private final NotificationSender notifications;
    private final Connections connections;
    private final LocationSearch locationSearch;
    private final List<IssueCategory> categories;
    private final List<ReportStatus> statuses;
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String JPEG_PREFIX = "data:image/jpeg;base64,";
    private static final int MAX_PHOTO_BYTES = 1024 * 1024;
    private static final int DUPLICATE_RADIUS_METERS = 50;

    interface Connections {
        Connection open() throws SQLException;
    }

    @Autowired
    public ReportController(UserRepository users, DistrictRepository districts, NotificationSender notifications)
            throws SQLException {
        this(users, districts, notifications, DatabaseConnection::openConnection, new PhotonLocationSearch());
    }

    ReportController(UserRepository users, DistrictRepository districts, NotificationSender notifications,
                     Connections connections, LocationSearch provider) throws SQLException {
        this.users = users;
        this.districts = districts;
        this.notifications = notifications;
        this.connections = connections;
        this.locationSearch = new LocationSearchProxy(provider);
        try (Connection connection = connections.open()) {
            var reports = new ReportRepository(connection);
            categories = reports.loadOrSeedCategories();
            statuses = reports.loadOrSeedStatuses();
        }
    }

    public enum Tag { NEAR_SCHOOL, NEAR_HOSPITAL, ACCESSIBILITY_HAZARD, PHOTO_EVIDENCE }
    public enum Strategy { SAFETY_FIRST, ACCESSIBILITY, REPORT_COUNT }

    public record ReportRequest(Subtype type, Details details, Map<String, Object> fields,
                                List<Tag> decorators, String photoUrl) {}
    public record DuplicateRequest(int duplicateId, Boolean confirmMatch) {}
    public record AssignRequest(int volunteerId) {}
    public record Summary(int id, Subtype type, Details details, String status, int reporterId,
                          OffsetDateTime createdAt, OffsetDateTime updatedAt) {}
    public record AdminReport(@JsonUnwrapped Summary report, List<Integer> assignedVolunteerIds,
                              List<DuplicateMatch> possibleDuplicates) {}
    public record VolunteerReport(int id, Subtype type, Details details, String status) {}
    public record ReportView(@JsonUnwrapped Summary report, Map<String, Object> fields, List<String> decorators,
                             String photoUrl, int urgencyScore, List<Integer> duplicateIds,
                             List<Integer> assignedVolunteerIds, List<Integer> originalIds,
                             List<DuplicateMatch> possibleDuplicates) {}

    @GetMapping("/reports/options")
    public Map<String, Object> options(HttpSession session) {
        AuthController.requireUser(session, users);
        return Map.of("districts", districts.findAll(), "types", Subtype.values(), "decorators", Tag.values());
    }

    @GetMapping("/reports/locations")
    public List<LocationSearch.Place> locations(@RequestParam String q, @RequestParam double lat,
                                                @RequestParam double lon, HttpSession session) {
        requireResident(session);
        if (q.isBlank() || q.length() > 256 || !Double.isFinite(lat) || !Double.isFinite(lon)
                || Math.abs(lat) > 90 || Math.abs(lon) > 180) {
            throw new ResponseStatusException(BAD_REQUEST, "Provide a valid address and map center");
        }
        try {
            return locationSearch.search(q, lat, lon);
        } catch (IOException e) {
            throw new ResponseStatusException(BAD_GATEWAY, "Address search unavailable", e);
        }
    }

    @PostMapping("/reports")
    @ResponseStatus(CREATED)
    public Summary create(@RequestBody ReportRequest request, HttpSession session) {
        User resident = requireResident(session);
        validate(request);
        IssueCategory category = category(request.type());
        return transaction(reports -> {
            int id = reports.create(request.details(), category.getId(), status("Pending").getId(), resident.getId(),
                    request.type(), request.fields(), decorators(request));
            return summary(find(reports, id, false));
        });
    }

    @GetMapping("/reports/me")
    public List<Summary> mine(HttpSession session) {
        User resident = requireResident(session);
        return transaction(reports -> reports.findByReporterId(resident.getId()).stream().map(this::summary).toList());
    }

    @GetMapping("/admin/reports")
    public List<AdminReport> all(HttpSession session) {
        AuthController.requireAdmin(session, users);
        return transaction(reports -> {
            var teams = reports.assignedVolunteers(null);
            var matches = reports.possibleDuplicates(null, DUPLICATE_RADIUS_METERS);
            return reports.findAll().stream()
                    .map(row -> new AdminReport(summary(row), teams.getOrDefault(row.id(), List.of()),
                            matches.getOrDefault(row.id(), List.of())))
                    .toList();
        });
    }

    @GetMapping("/volunteers/me/reports")
    public List<VolunteerReport> assignedToMe(HttpSession session) {
        User user = AuthController.requireUser(session, users);
        return transaction(reports -> reports.findByVolunteerId(user.getId()).stream()
                .map(this::summary)
                .map(r -> new VolunteerReport(r.id(), r.type(), r.details(), r.status()))
                .toList());
    }

    @GetMapping("/reports/{id}")
    public ReportView get(@PathVariable int id, @RequestParam(defaultValue = "SAFETY_FIRST") Strategy strategy,
                          HttpSession session) {
        User user = AuthController.requireUser(session, users);
        return transaction(reports -> {
            ReportRow row = find(reports, id, false);
            requireOwnerOrAdmin(user, row);
            Summary summary = summary(row);
            Map<String, Object> fields = reports.getSubtype(id, summary.type()).orElseGet(LinkedHashMap::new);
            fields.values().removeIf(Objects::isNull);
            List<Decorator> tags = reports.getDecoratorsByReportId(id);
            String photo = tags.stream().filter(t -> t.type().equals("PHOTO_EVIDENCE"))
                    .map(t -> JSON.readTree(t.configuration()).path("photoUrl").asString())
                    .findFirst().orElse(null);
            Report report = buildReport(summary, fields, photo);
            for (Decorator tag : tags) {
                report = switch (Tag.valueOf(tag.type())) {
                    case NEAR_SCHOOL -> new NearSchoolDecorator(report);
                    case NEAR_HOSPITAL -> new NearHospitalDecorator(report);
                    case ACCESSIBILITY_HAZARD -> new AccessibilityHazardDecorator(report);
                    case PHOTO_EVIDENCE -> new PhotoEvidenceDecorator(report);
                };
            }
            List<Integer> duplicates = reports.getDuplicates(id).stream().map(ReportRow::id).toList();
            int score = switch (strategy) {
                case SAFETY_FIRST -> new SafetyFirstStrategy().calculate(report);
                case ACCESSIBILITY -> new AccessibilityStrategy().calculate(report);
                case REPORT_COUNT -> new ReportCountStrategy().calculate(report, duplicates.size());
            };
            boolean admin = AuthController.isAdmin(user);
            return new ReportView(summary, fields, tags.stream().map(Decorator::type).toList(), photo, score,
                    admin ? duplicates : List.of(), admin ? team(reports, id) : List.of(),
                    admin ? reports.originalIds(id) : List.of(), admin ? matchesFor(reports, id) : List.of());
        });
    }

    @PutMapping("/reports/{id}")
    public Summary update(@PathVariable int id, @RequestBody ReportRequest request, HttpSession session) {
        User resident = requireResident(session);
        return transaction(reports -> {
            ReportRow row = find(reports, id, true);
            requireOwnerOrAdmin(resident, row);
            requirePending(row);
            validate(request);
            if (request.type() != summary(row).type()) {
                throw new ResponseStatusException(BAD_REQUEST, "Report type cannot be changed");
            }
            reports.update(id, request.details());
            // PUT replaces the form. Clear optional fields the resident removed.
            Map<String, Object> fields = new LinkedHashMap<>(request.fields());
            for (String name : ReportCreator.forType(request.type()).fields().keySet()) {
                fields.putIfAbsent(name, name.equals("is_completely_out") ? true : null);
            }
            reports.saveSubtype(id, request.type(), fields);
            reports.removeAllDecorators(id);
            for (Decorator tag : decorators(request)) reports.addDecorator(id, tag.type(), tag.configuration());
            return summary(find(reports, id, false));
        });
    }

    @DeleteMapping("/reports/{id}")
    @ResponseStatus(NO_CONTENT)
    public void delete(@PathVariable int id, HttpSession session) {
        User user = AuthController.requireUser(session, users);
        transaction(reports -> {
            ReportRow row = find(reports, id, true);
            requireOwnerOrAdmin(user, row);
            if (!AuthController.isAdmin(user)) requirePending(row);
            if (!reports.deleteWithDetails(id)) {
                throw new ResponseStatusException(CONFLICT, "Report is linked to other work");
            }
            return null;
        });
    }

    private static List<Integer> team(ReportRepository reports, int id) throws SQLException {
        return reports.assignedVolunteers(id).getOrDefault(id, List.of());
    }

    @PatchMapping("/admin/reports/{id}/{action:assign|unassign}")
    public AdminReport changeTeam(@PathVariable int id, @PathVariable String action,
                                  @RequestBody(required = false) AssignRequest request, HttpSession session) {
        AuthController.requireAdmin(session, users);
        if (request == null || request.volunteerId() <= 0) {
            throw new ResponseStatusException(BAD_REQUEST, "Choose a volunteer");
        }
        int volunteerId = request.volunteerId();
        boolean adding = action.equals("assign");
        User volunteer = users.findById(volunteerId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Volunteer not found"));

        record TeamChange(AdminReport result, Report statusChange) {}
        TeamChange change = transaction(reports -> {
            ReportRow row = find(reports, id, true);
            boolean pending = row.statusId() == status("Pending").getId();
            if (!pending && row.statusId() != status("Assigned").getId()) {
                throw new ResponseStatusException(CONFLICT, "Only pending or assigned reports can change volunteers");
            }
            List<Integer> current = team(reports, id);
            if (adding) {
                if (current.contains(volunteerId)) {
                    throw new ResponseStatusException(CONFLICT, "Volunteer already assigned");
                }
                if (!reports.assignVolunteer(id, volunteerId)) {
                    throw new ResponseStatusException(NOT_FOUND, "User is not registered as a volunteer");
                }
            } else if (!reports.unassignVolunteer(id, volunteerId)) {
                throw new ResponseStatusException(NOT_FOUND, "Volunteer is not assigned to this report");
            }

            // Only the first assignment and the last removal change the report's state.
            List<Integer> updated = team(reports, id);
            Report changed = null;
            if (adding && pending || !adding && updated.isEmpty() && !pending) {
                changed = transition(reports, row, action);
            }
            return new TeamChange(new AdminReport(summary(find(reports, id, false)), updated, matchesFor(reports, id)), changed);
        });
        if (change.statusChange() != null) notifyReporter(change.statusChange());
        notifications.send(volunteer, (adding ? "You have been assigned to" : "You have been removed from")
                + " report #" + id + " \"" + change.result().report().details().title() + "\".");
        return change.result();
    }

    @PatchMapping("/admin/reports/{id}/{action:start|resolve|reject|reopen}")
    public Summary changeStatus(@PathVariable int id, @PathVariable String action, HttpSession session) {
        AuthController.requireAdmin(session, users);
        record Change(Report report, Summary summary) {}
        Change changed = transaction(reports -> {
            ReportRow row = find(reports, id, true);
            Report report = transition(reports, row, action);
            if (action.equals("start") && team(reports, id).isEmpty()) {
                throw new ResponseStatusException(CONFLICT, "Assign a volunteer before starting work");
            }
            reports.updateVolunteerStatus(id, report.getStatus().getName().toLowerCase(Locale.ROOT).replace(' ', '_'));
            return new Change(report, summary(find(reports, id, false)));
        });
        notifyReporter(changed.report());
        return changed.summary();
    }

    private Report transition(ReportRepository reports, ReportRow row, String action) throws SQLException {
        Summary current = summary(row);
        var fields = reports.getSubtype(row.id(), current.type()).orElse(Map.of());
        Report report = buildReport(current, fields, null);
        ReportState state = report.getState();
        String next;
        try {
            next = switch (action) {
                case "assign" -> { state.assign(report); yield "Assigned"; }
                case "unassign" -> { state.unassign(report); yield "Pending"; }
                case "start" -> { state.startWork(report); yield "In Progress"; }
                case "resolve" -> { state.resolve(report); yield "Resolved"; }
                case "reject" -> { state.reject(report); yield "Rejected"; }
                case "reopen" -> { state.reopen(report); yield "In Progress"; }
                default -> throw new ResponseStatusException(BAD_REQUEST, "Unknown action");
            };
        } catch (IllegalStateException e) {
            throw new ResponseStatusException(CONFLICT, e.getMessage());
        }
        report.changeStatus(status(next));
        if (!reports.updateStatus(row.id(), row.statusId(), report.getStatus().getId())) {
            throw new ResponseStatusException(CONFLICT, "Report status changed. Refresh and try again.");
        }
        return report;
    }

    // Publish only after the new status has committed.
    private void notifyReporter(Report report) {
        var publisher = new ReportPublisher();
        publisher.subscribe(new ReportSubscriber(report.getReporter(), report, notifications));
        publisher.notifySubscribers();
    }

    private static List<DuplicateMatch> matchesFor(ReportRepository reports, int id) throws SQLException {
        return reports.possibleDuplicates(id, DUPLICATE_RADIUS_METERS).getOrDefault(id, List.of());
    }

    @PostMapping("/admin/reports/{id}/duplicates")
    @ResponseStatus(NO_CONTENT)
    public void linkDuplicate(@PathVariable int id, @RequestBody DuplicateRequest request, HttpSession session) {
        AuthController.requireAdmin(session, users);
        if (id == request.duplicateId()) throw new ResponseStatusException(BAD_REQUEST, "Choose two different reports");
        transaction(reports -> {
            // Lock in a consistent order. A resident may have moved the pin during review.
            find(reports, Math.min(id, request.duplicateId()), true);
            find(reports, Math.max(id, request.duplicateId()), true);
            if (Boolean.TRUE.equals(request.confirmMatch())
                    && matchesFor(reports, id).stream().noneMatch(m -> m.id() == request.duplicateId())) {
                throw new ResponseStatusException(CONFLICT, "This match has changed. Refresh the reports and review it again.");
            }
            if (reports.originalIds(id).contains(request.duplicateId())) {
                throw new ResponseStatusException(CONFLICT, "These reports are already linked");
            }
            return reports.addDuplicate(id, request.duplicateId());
        });
    }

    @DeleteMapping("/admin/reports/{id}/duplicates/{duplicateId}")
    @ResponseStatus(NO_CONTENT)
    public void unlinkDuplicate(@PathVariable int id, @PathVariable int duplicateId, HttpSession session) {
        AuthController.requireAdmin(session, users);
        if (!transaction(reports -> reports.removeDuplicate(id, duplicateId))) {
            throw new ResponseStatusException(NOT_FOUND, "Duplicate link not found");
        }
    }

    private User requireResident(HttpSession session) {
        User user = AuthController.requireUser(session, users);
        if (!Role.RESIDENT.equalsIgnoreCase(user.getRole().getName())) {
            throw new ResponseStatusException(FORBIDDEN, "Residents only");
        }
        return user;
    }

    private static void requireOwnerOrAdmin(User user, ReportRow row) {
        if (!AuthController.isAdmin(user) && user.getId() != row.reporterId()) {
            throw new ResponseStatusException(FORBIDDEN, "This report belongs to another resident");
        }
    }

    private void requirePending(ReportRow row) {
        if (row.statusId() != status("Pending").getId()) {
            throw new ResponseStatusException(CONFLICT, "Only pending reports can be changed");
        }
    }

    private void validate(ReportRequest request) {
        Details d = request.details();
        if (request.type() == null || d == null || d.title() == null || d.title().isBlank()
                || d.severity() < 1 || d.severity() > 5 || !districts.existsById(d.districtId())) {
            throw new ResponseStatusException(BAD_REQUEST, "Provide a type, title, valid district and severity from 1 to 5");
        }
        if ((d.latitude() == null) != (d.longitude() == null)
                || d.latitude() != null && (d.latitude().abs().compareTo(BigDecimal.valueOf(90)) > 0
                || d.longitude().abs().compareTo(BigDecimal.valueOf(180)) > 0)) {
            throw new ResponseStatusException(BAD_REQUEST, "Provide a valid latitude and longitude together");
        }
        if (request.fields() == null || request.fields().isEmpty()) {
            throw new ResponseStatusException(BAD_REQUEST, "Provide details for this report type");
        }
        validatePhoto(request.photoUrl());
        var allowed = ReportCreator.forType(request.type()).fields();
        request.fields().forEach((name, value) -> {
            if (!allowed.containsKey(name) || !allowed.get(name).isInstance(value)
                    || value instanceof Number n && (!Double.isFinite(n.doubleValue()) || n.doubleValue() < 0)
                    || value instanceof String s && s.isBlank()) {
                throw new ResponseStatusException(BAD_REQUEST, "Invalid field for " + request.type() + " - " + name);
            }
        });
    }

    // Keep existing web links valid. The form sends resized JPEGs in the same photo field.
    private static void validatePhoto(String photo) {
        if (photo == null || photo.isBlank()) return;
        if (!photo.startsWith(JPEG_PREFIX)) {
            if (photo.length() <= 4096) {
                try {
                    URI link = URI.create(photo);
                    if (link.getHost() != null && ("https".equalsIgnoreCase(link.getScheme())
                            || "http".equalsIgnoreCase(link.getScheme()))) return;
                } catch (IllegalArgumentException ignored) {
                    // Invalid link.
                }
            }
            throw new ResponseStatusException(BAD_REQUEST, "Choose a JPEG photo or provide a valid photo link");
        }
        if (photo.length() - JPEG_PREFIX.length() > 4 * ((MAX_PHOTO_BYTES + 2) / 3)) {
            throw new ResponseStatusException(BAD_REQUEST, "The resized photo must be at most 1 MB");
        }
        var reader = ImageIO.getImageReadersByFormatName("JPEG").next();
        try {
            byte[] bytes = Base64.getDecoder().decode(photo.substring(JPEG_PREFIX.length()));
            if (bytes.length > MAX_PHOTO_BYTES) throw new IOException("Photo too large");
            try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
                reader.setInput(input);
                if (reader.getWidth(0) > 1280 || reader.getHeight(0) > 1280) {
                    throw new ResponseStatusException(BAD_REQUEST, "The resized photo must fit within 1280 × 1280 pixels");
                }
                reader.read(0);
            }
        } catch (IllegalArgumentException | IOException e) {
            throw new ResponseStatusException(BAD_REQUEST, "Invalid JPEG photo", e);
        } finally {
            reader.dispose();
        }
    }

    private static List<Decorator> decorators(ReportRequest request) {
        Set<Tag> tags = new LinkedHashSet<>();
        if (request.decorators() != null) tags.addAll(request.decorators());
        if (tags.contains(null)) throw new ResponseStatusException(BAD_REQUEST, "Invalid decorator");
        String photo = request.photoUrl();
        String configuration = null;
        if (photo != null && !photo.isBlank()) {
            tags.add(Tag.PHOTO_EVIDENCE);
            configuration = JSON.writeValueAsString(Map.of("photoUrl", photo));
        } else if (tags.contains(Tag.PHOTO_EVIDENCE)) {
            throw new ResponseStatusException(BAD_REQUEST, "Photo evidence requires a photo URL");
        }
        List<Decorator> result = new ArrayList<>();
        for (Tag tag : tags) {
            result.add(new Decorator(tag.name(), tag == Tag.PHOTO_EVIDENCE ? configuration : null));
        }
        return result;
    }

    private static ReportRow find(ReportRepository reports, int id, boolean lock) throws SQLException {
        return reports.findById(id, lock).orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Report not found"));
    }

    private ReportStatus status(String name) {
        return statuses.stream().filter(s -> s.getName().equalsIgnoreCase(name)).findFirst().orElseThrow();
    }

    private IssueCategory category(Subtype type) {
        return categories.stream().filter(c -> c.getName().equalsIgnoreCase(type.name())).findFirst().orElseThrow();
    }

    private Summary summary(ReportRow row) {
        IssueCategory category = categories.stream().filter(c -> c.getId() == row.categoryId()).findFirst().orElseThrow();
        ReportStatus status = statuses.stream().filter(s -> s.getId() == row.statusId()).findFirst().orElseThrow();
        return new Summary(row.id(), Subtype.valueOf(category.getName().toUpperCase(Locale.ROOT)), row.details(),
                status.getName(), row.reporterId(), row.createdAt(), row.updatedAt());
    }

    private Report buildReport(Summary summary, Map<String, Object> fields, String photo) {
        Details d = summary.details();
        ReportState state = switch (summary.status().toLowerCase(Locale.ROOT)) {
            case "pending" -> new PendingState();
            case "assigned" -> new AssignedState();
            case "in progress" -> new InProgressState();
            case "resolved" -> new ResolvedState();
            case "rejected" -> new RejectedState();
            default -> throw new ResponseStatusException(CONFLICT, "Unknown report status");
        };
        District district = districts.findAll().stream().filter(item -> item.getId() == d.districtId()).findFirst().orElseThrow();
        Resident reporter = (Resident) users.findById(summary.reporterId()).orElseThrow();
        var data = new Report.Data(summary.id(), d.title(), d.description(),
                d.latitude() == null ? 0 : d.latitude().doubleValue(), d.longitude() == null ? 0 : d.longitude().doubleValue(),
                photo, summary.createdAt().toLocalDate(), status(summary.status()), category(summary.type()), district, reporter, state);
        return ReportCreator.forType(summary.type()).create(data, fields);
    }

    private interface Operation<T> {
        T run(ReportRepository reports) throws SQLException;
    }

    private <T> T transaction(Operation<T> operation) {
        try (Connection connection = connections.open()) {
            connection.setAutoCommit(false);
            try {
                T result = operation.run(new ReportRepository(connection));
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            if ("23503".equals(e.getSQLState())) {
                throw new ResponseStatusException(CONFLICT, "Report is linked to other work or a reference changed", e);
            }
            throw new ResponseStatusException(INTERNAL_SERVER_ERROR, "Could not access reports", e);
        }
    }
}
