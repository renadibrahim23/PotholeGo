package com.community.repository;

import java.sql.Date;
import java.sql.Timestamp;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.community.command.volunteer.VolunteerService;
import com.community.database.DatabaseConnection;
import com.community.model.lookup.Skill;
import com.community.model.user.Volunteer;
import com.community.model.volunteer.HoursLog;
import com.community.model.volunteer.VolunteerTask;

// It is also the Receiver of the Command patter
@Repository
public class VolunteerRepository implements VolunteerService {
    private static final String SELECT_VOLUNTEER =
            "SELECT u.id, u.name, u.email, v.phone, v.availability, v.registered_at, "
                    + "COALESCE((SELECT SUM(h.hours) FROM volunteer_hours h WHERE h.volunteer_id = v.user_id), 0) AS total_hours "
                    + "FROM volunteers v JOIN users u ON u.id = v.user_id ";

    private static final String SELECT_TASK =
            "SELECT t.id, t.title, t.description, t.task_date, t.volunteers_needed, t.status, "
                    + "s.id AS skill_id, s.name AS skill_name, e.id AS event_id, e.title AS event_title "
                    + "FROM volunteer_tasks t LEFT JOIN skills s ON s.id = t.required_skill_id "
                    + "LEFT JOIN events e ON e.id = t.event_id ";

    private final DatabaseConnection db = DatabaseConnection.getInstance();

    public VolunteerRepository() {
        synchronized (db) {
            try (ResultSet rs = db.query("SELECT 1 FROM skills LIMIT 1")) {
                if (!rs.next()) {
                    db.execute("INSERT INTO skills (name) VALUES (?)", "Road Repair");
                    db.execute("INSERT INTO skills (name) VALUES (?)", "Electrical");
                    db.execute("INSERT INTO skills (name) VALUES (?)", "Construction");
                    db.execute("INSERT INTO skills (name) VALUES (?)", "First Aid");
                    db.execute("INSERT INTO skills (name) VALUES (?)", "Event Organizing");
                    db.execute("INSERT INTO skills (name) VALUES (?)", "Driving");
                }
            } catch (SQLException e) {
                throw new IllegalStateException("Could not seed volunteer skills", e);
            }
        }
    }

    // Receiver methods (VolunteerService), called by the commands
    @Override
    public void assign(int taskId, int volunteerId) {
        VolunteerTask task = loadTask(taskId);
        task.assign(volunteerId);            // State: throws if not allowed, may switch to FULL
        synchronized (db) {
            try {
                db.execute("INSERT INTO task_assignments (task_id, volunteer_id) VALUES (?, ?)",
                        taskId, volunteerId);
            } catch (SQLException e) {
                throw new IllegalStateException("Could not assign volunteer", e);
            }
        }
        setTaskStatus(taskId, task.getStatus());
    }

    @Override
    public void unassign(int taskId, int volunteerId) {
        VolunteerTask task = loadTask(taskId);
        task.unassign(volunteerId);          // State: throws if not allowed, FULL goes back to OPEN
        synchronized (db) {
            try {
                db.execute("DELETE FROM task_assignments WHERE task_id = ? AND volunteer_id = ?",
                        taskId, volunteerId);
            } catch (SQLException e) {
                throw new IllegalStateException("Could not unassign volunteer", e);
            }
        }
        setTaskStatus(taskId, task.getStatus());
    }

    @Override
    public void complete(int taskId) {
        VolunteerTask task = loadTask(taskId);
        task.complete();                     // State: only FULL can be completed
        setTaskStatus(taskId, task.getStatus());
    }

    @Override
    public void cancel(int taskId) {
        VolunteerTask task = loadTask(taskId);
        task.cancel();                       // State: OPEN or FULL can be cancelled
        setTaskStatus(taskId, task.getStatus());
    }

    // loads the task with its assigned volunteers and its current state
    private VolunteerTask loadTask(int taskId) {
        return findTask(taskId)
                .orElseThrow(() -> new IllegalArgumentException("No task with id " + taskId));
    }

    @Override
    public int logHours(int volunteerId, Integer taskId, double hours) {
        if (hours <= 0) {
            throw new IllegalArgumentException("Hours must be positive");
        }
        synchronized (db) {
            try (ResultSet rs = db.query(
                    "INSERT INTO volunteer_hours (volunteer_id, task_id, hours) VALUES (?, ?, ?) RETURNING id",
                    volunteerId, taskId, hours)) {
                rs.next();
                return rs.getInt(1);
            } catch (SQLException e) {
                throw new IllegalStateException("Could not log hours: " + e.getMessage(), e);
            }
        }
    }

    @Override
    public void deleteHoursLog(int logId) {
        synchronized (db) {
            try {
                db.execute("DELETE FROM volunteer_hours WHERE id = ?", logId);
            } catch (SQLException e) {
                throw new IllegalStateException("Could not delete hours log", e);
            }
        }
    }

    // writes the status directly, without the state rules: used to save a state change and by undo (restore)
    @Override
    public void setTaskStatus(int taskId, VolunteerTask.Status status) {
        synchronized (db) {
            try {
                db.execute("UPDATE volunteer_tasks SET status = ? WHERE id = ?", status.name(), taskId);
            } catch (SQLException e) {
                throw new IllegalStateException("Could not change task status", e);
            }
        }
    }

    @Override
    public VolunteerTask.Status getTaskStatus(int taskId) {
        synchronized (db) {
            try (ResultSet rs = db.query("SELECT status FROM volunteer_tasks WHERE id = ?", taskId)) {
                if (!rs.next()) {
                    throw new IllegalArgumentException("No task with id " + taskId);
                }
                return VolunteerTask.Status.valueOf(rs.getString(1));
            } catch (SQLException e) {
                throw new IllegalStateException("Could not read task status", e);
            }
        }
    }

    // Volunteers: user register as a volunteer
    public Volunteer register(int userId, String phone, String availability) {
        synchronized (db) {
            try {
                db.execute("INSERT INTO volunteers (user_id, phone, availability) VALUES (?, ?, ?)",
                        userId, phone, availability);
            } catch (SQLException e) {
                throw new IllegalStateException("Could not register volunteer", e);
            }
        }
        return findById(userId).orElseThrow();
    }

    public void update(Volunteer v) {
        synchronized (db) {
            try {
                db.execute("UPDATE volunteers SET phone = ?, availability = ? WHERE user_id = ?",
                        v.getPhone(), v.getAvailability(), v.getId());
            } catch (SQLException e) {
                throw new IllegalStateException("Could not update volunteer", e);
            }
        }
    }

    // removes the volunteer profile only; the user account stays
    public void delete(int volunteerId) {
        synchronized (db) {
            try {
                // their places free up: FULL tasks they were on go back to OPEN
                db.execute("UPDATE volunteer_tasks SET status = 'OPEN' WHERE status = 'FULL' "
                        + "AND id IN (SELECT task_id FROM task_assignments WHERE volunteer_id = ?)", volunteerId);
                db.execute("DELETE FROM volunteers WHERE user_id = ?", volunteerId);
            } catch (SQLException e) {
                throw new IllegalStateException("Could not delete volunteer", e);
            }
        }
    }

    public boolean isVolunteer(int userId) {
        return findById(userId).isPresent();
    }

    public Optional<Volunteer> findById(int volunteerId) {
        List<Volunteer> found = findVolunteers(SELECT_VOLUNTEER + "WHERE v.user_id = ?", volunteerId);
        return found.isEmpty() ? Optional.empty() : Optional.of(found.get(0));
    }

    public List<Volunteer> findAll() {
        return findVolunteers(SELECT_VOLUNTEER + "ORDER BY u.name");
    }

    // volunteers who have the skill the task needs (all volunteers if it needs none)
    // and are not already assigned to it
    public List<Volunteer> findMatchingVolunteers(int taskId) {
        return findVolunteers(SELECT_VOLUNTEER
                + "WHERE NOT EXISTS (SELECT 1 FROM task_assignments a "
                + "                  WHERE a.task_id = ? AND a.volunteer_id = v.user_id) "
                + "AND ((SELECT required_skill_id FROM volunteer_tasks WHERE id = ?) IS NULL "
                + "  OR EXISTS (SELECT 1 FROM volunteer_skills vs WHERE vs.volunteer_id = v.user_id "
                + "             AND vs.skill_id = (SELECT required_skill_id FROM volunteer_tasks WHERE id = ?))) "
                + "ORDER BY u.name", taskId, taskId, taskId);
    }

    public List<Volunteer> findByTask(int taskId) {
        return findVolunteers(SELECT_VOLUNTEER
                + "JOIN task_assignments a ON a.volunteer_id = v.user_id WHERE a.task_id = ? ORDER BY u.name",
                taskId);
    }

    private List<Volunteer> findVolunteers(String sql, Object... params) {
        List<Volunteer> result = new ArrayList<>();
        synchronized (db) {
            try (ResultSet rs = db.query(sql, params)) {
                while (rs.next()) {
                    result.add(toVolunteer(rs));
                }
            } catch (SQLException e) {
                throw new IllegalStateException("Could not load volunteers", e);
            }
        }
        for (Volunteer v : result) {
            v.setSkills(findSkills(v.getId()));
        }
        return result;
    }

    private Volunteer toVolunteer(ResultSet rs) throws SQLException {
        Volunteer v = new Volunteer();
        v.setId(rs.getInt("id"));
        v.setName(rs.getString("name"));
        v.setEmail(rs.getString("email"));
        v.setPhone(rs.getString("phone"));
        v.setAvailability(rs.getString("availability"));
        Date registered = rs.getDate("registered_at");
        v.setRegisteredAt(registered == null ? null : registered.toLocalDate());
        v.setTotalHours(rs.getDouble("total_hours"));
        return v;
    }

    // Skills

    public List<Skill> findAllSkills() {
        return findSkillList("SELECT id, name FROM skills ORDER BY name");
    }

    public List<Skill> findSkills(int volunteerId) {
        return findSkillList("SELECT s.id, s.name FROM skills s "
                + "JOIN volunteer_skills vs ON vs.skill_id = s.id WHERE vs.volunteer_id = ? ORDER BY s.name",
                volunteerId);
    }

    public void addSkill(int volunteerId, int skillId) {
        synchronized (db) {
            try {
                db.execute("INSERT INTO volunteer_skills (volunteer_id, skill_id) VALUES (?, ?) "
                        + "ON CONFLICT DO NOTHING", volunteerId, skillId);
            } catch (SQLException e) {
                throw new IllegalStateException("Could not add skill", e);
            }
        }
    }

    public void removeSkill(int volunteerId, int skillId) {
        synchronized (db) {
            try {
                db.execute("DELETE FROM volunteer_skills WHERE volunteer_id = ? AND skill_id = ?",
                        volunteerId, skillId);
            } catch (SQLException e) {
                throw new IllegalStateException("Could not remove skill", e);
            }
        }
    }

    private List<Skill> findSkillList(String sql, Object... params) {
        List<Skill> result = new ArrayList<>();
        synchronized (db) {
            try (ResultSet rs = db.query(sql, params)) {
                while (rs.next()) {
                    result.add(new Skill(rs.getInt("id"), rs.getString("name")));
                }
            } catch (SQLException e) {
                throw new IllegalStateException("Could not load skills", e);
            }
        }
        return result;
    }

    // Tasks

    public VolunteerTask createTask(VolunteerTask t) {
        synchronized (db) {
            try (ResultSet rs = db.query(
                    "INSERT INTO volunteer_tasks (title, description, required_skill_id, task_date, volunteers_needed, status, event_id) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING id",
                    t.getTitle(), t.getDescription(),
                    t.getRequiredSkill() == null ? null : t.getRequiredSkill().getId(),
                    t.getTaskDate() == null ? null : Date.valueOf(t.getTaskDate()),
                    t.getVolunteersNeeded(), t.getStatus().name(), t.getEventId())) {
                rs.next();
                t.setId(rs.getInt(1));
                return t;
            } catch (SQLException e) {
                throw new IllegalStateException("Could not create task", e);
            }
        }
    }

    public VolunteerTask updateTask(VolunteerTask t) {
        synchronized (db) {
            try {
                db.execute("UPDATE volunteer_tasks SET title = ?, description = ?, required_skill_id = ?, "
                                + "task_date = ?, volunteers_needed = ?, status = ?, event_id = ? WHERE id = ?",
                        t.getTitle(), t.getDescription(),
                        t.getRequiredSkill() == null ? null : t.getRequiredSkill().getId(),
                        t.getTaskDate() == null ? null : Date.valueOf(t.getTaskDate()),
                        t.getVolunteersNeeded(), t.getStatus().name(), t.getEventId(), t.getId());
                return t;
            } catch (SQLException e) {
                throw new IllegalStateException("Could not update task", e);
            }
        }
    }

    // the event a task belongs to: its title, status and start date (for checks in the facade)
    public record EventInfo(int id, String title, String status, LocalDate date) {
    }

    public Optional<EventInfo> findEvent(int eventId) {
        synchronized (db) {
            try (ResultSet rs = db.query("SELECT id, title, status, starts_at FROM events WHERE id = ?", eventId)) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                Timestamp start = rs.getTimestamp("starts_at");
                return Optional.of(new EventInfo(rs.getInt("id"), rs.getString("title"), rs.getString("status"),
                        start == null ? null : start.toLocalDateTime().toLocalDate()));
            } catch (SQLException e) {
                throw new IllegalStateException("Could not load event", e);
            }
        }
    }

    public void deleteTask(int taskId) {
        synchronized (db) {
            try {
                db.execute("DELETE FROM volunteer_tasks WHERE id = ?", taskId);
            } catch (SQLException e) {
                throw new IllegalStateException("Could not delete task", e);
            }
        }
    }

    public Optional<VolunteerTask> findTask(int taskId) {
        List<VolunteerTask> found = findTasks(SELECT_TASK + "WHERE t.id = ?", taskId);
        return found.isEmpty() ? Optional.empty() : Optional.of(found.get(0));
    }

    public List<VolunteerTask> findAllTasks() {
        return findTasks(SELECT_TASK + "ORDER BY t.task_date NULLS LAST, t.id");
    }

    // tasks a volunteer is assigned to ("My tasks")
    public List<VolunteerTask> findTasksForVolunteer(int volunteerId) {
        return findTasks(SELECT_TASK + "JOIN task_assignments a ON a.task_id = t.id "
                + "WHERE a.volunteer_id = ? ORDER BY t.task_date NULLS LAST, t.id", volunteerId);
    }

    private List<VolunteerTask> findTasks(String sql, Object... params) {
        List<VolunteerTask> result = new ArrayList<>();
        synchronized (db) {
            try (ResultSet rs = db.query(sql, params)) {
                while (rs.next()) {
                    result.add(toTask(rs));
                }
            } catch (SQLException e) {
                throw new IllegalStateException("Could not load tasks", e);
            }
        }
        for (VolunteerTask t : result) {
            t.setAssignedVolunteerIds(findAssignedIds(t.getId()));
        }
        return result;
    }

    private VolunteerTask toTask(ResultSet rs) throws SQLException {
        VolunteerTask t = new VolunteerTask();
        t.setId(rs.getInt("id"));
        t.setTitle(rs.getString("title"));
        t.setDescription(rs.getString("description"));
        Date date = rs.getDate("task_date");
        t.setTaskDate(date == null ? null : date.toLocalDate());
        t.setVolunteersNeeded(rs.getInt("volunteers_needed"));
        // the saved status picks the State object (OpenState, FullState, ...)
        t.setStatus(VolunteerTask.Status.valueOf(rs.getString("status")));
        int eventId = rs.getInt("event_id");
        if (!rs.wasNull()) {
            t.setEventId(eventId);
            t.setEventTitle(rs.getString("event_title"));
        }
        int skillId = rs.getInt("skill_id");
        if (!rs.wasNull()) {
            t.setRequiredSkill(new Skill(skillId, rs.getString("skill_name")));
        }
        return t;
    }

    private List<Integer> findAssignedIds(int taskId) {
        List<Integer> ids = new ArrayList<>();
        synchronized (db) {
            try (ResultSet rs = db.query("SELECT volunteer_id FROM task_assignments WHERE task_id = ?", taskId)) {
                while (rs.next()) {
                    ids.add(rs.getInt(1));
                }
            } catch (SQLException e) {
                throw new IllegalStateException("Could not load assignments", e);
            }
        }
        return ids;
    }

    // Hours

    public List<HoursLog> findHours(int volunteerId) {
        List<HoursLog> result = new ArrayList<>();
        synchronized (db) {
            try (ResultSet rs = db.query("SELECT id, volunteer_id, task_id, hours, work_date "
                    + "FROM volunteer_hours WHERE volunteer_id = ? ORDER BY work_date DESC, id DESC", volunteerId)) {
                while (rs.next()) {
                    int taskId = rs.getInt("task_id");
                    Integer task = rs.wasNull() ? null : taskId;
                    LocalDate day = rs.getDate("work_date").toLocalDate();
                    result.add(new HoursLog(rs.getInt("id"), rs.getInt("volunteer_id"), task,
                            rs.getDouble("hours"), day));
                }
            } catch (SQLException e) {
                throw new IllegalStateException("Could not load hours", e);
            }
        }
        return result;
    }

    public double totalHours(int volunteerId) {
        synchronized (db) {
            try (ResultSet rs = db.query(
                    "SELECT COALESCE(SUM(hours), 0) FROM volunteer_hours WHERE volunteer_id = ?", volunteerId)) {
                rs.next();
                return rs.getDouble(1);
            } catch (SQLException e) {
                throw new IllegalStateException("Could not load total hours", e);
            }
        }
    }
}
