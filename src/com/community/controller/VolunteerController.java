package com.community.controller;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.community.facade.VolunteerFacade;
import com.community.model.lookup.Skill;
import com.community.model.user.User;
import com.community.model.volunteer.ActionLog;
import com.community.model.volunteer.HoursLog;
import com.community.model.volunteer.VolunteerTask;
import com.community.repository.UserRepository;
import com.community.view.VolunteerView;

import jakarta.servlet.http.HttpSession;

// Volunteer module API. It only talks to VolunteerFacade
@RestController
@RequestMapping("/api")
public class VolunteerController {
    private final VolunteerFacade volunteers;
    private final UserRepository users;

    public VolunteerController(VolunteerFacade volunteers, UserRepository users) {
        this.volunteers = volunteers;
        this.users = users;
    }

    public record RegisterRequest(String phone, String availability, List<Integer> skillIds) {
    }

    public record ProfileRequest(String phone, String availability) {
    }

    public record TaskRequest(String title, String description, Integer requiredSkillId,
                              LocalDate taskDate, Integer volunteersNeeded, Integer eventId) {
    }

    public record AssignRequest(int volunteerId) {
    }

    public record HoursRequest(int volunteerId, Integer taskId, double hours) {
    }

    // Any logged-in user: my volunteer profile

    @GetMapping("/volunteers/skills")
    public List<Skill> skills() {
        return volunteers.allSkills();
    }

    @GetMapping("/volunteers/me")
    public ResponseEntity<VolunteerView> me(HttpSession session) {
        User user = AuthController.requireUser(session, users);
        if (!volunteers.isVolunteer(user.getId())) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(VolunteerView.from(volunteers.getVolunteer(user.getId())));
    }

    @PostMapping("/volunteers/me")
    @ResponseStatus(HttpStatus.CREATED)
    public VolunteerView register(@RequestBody RegisterRequest req, HttpSession session) {
        User user = AuthController.requireUser(session, users);
        return VolunteerView.from(volunteers.register(user.getId(), req.phone(), req.availability(), req.skillIds()));
    }

    @PutMapping("/volunteers/me")
    public VolunteerView updateProfile(@RequestBody ProfileRequest req, HttpSession session) {
        User user = AuthController.requireUser(session, users);
        return VolunteerView.from(volunteers.updateProfile(user.getId(), req.phone(), req.availability()));
    }

    @PostMapping("/volunteers/me/skills/{skillId}")
    public VolunteerView addSkill(@PathVariable int skillId, HttpSession session) {
        User user = AuthController.requireUser(session, users);
        volunteers.addSkill(user.getId(), skillId);
        return VolunteerView.from(volunteers.getVolunteer(user.getId()));
    }

    @DeleteMapping("/volunteers/me/skills/{skillId}")
    public VolunteerView removeSkill(@PathVariable int skillId, HttpSession session) {
        User user = AuthController.requireUser(session, users);
        volunteers.removeSkill(user.getId(), skillId);
        return VolunteerView.from(volunteers.getVolunteer(user.getId()));
    }

    @GetMapping("/volunteers/me/tasks")
    public List<VolunteerTask> myTasks(HttpSession session) {
        User user = AuthController.requireUser(session, users);
        return volunteers.myTasks(user.getId());
    }

    @GetMapping("/volunteers/me/hours")
    public List<HoursLog> myHours(HttpSession session) {
        User user = AuthController.requireUser(session, users);
        return volunteers.hours(user.getId());
    }

    @GetMapping(value = "/volunteers/me/certificate", produces = MediaType.TEXT_PLAIN_VALUE)
    public String myCertificate(HttpSession session) {
        User user = AuthController.requireUser(session, users);
        return volunteers.certificate(user.getId());
    }

    // Admin: volunteers
    @GetMapping("/admin/volunteers")
    public List<VolunteerView> allVolunteers(HttpSession session) {
        AuthController.requireAdmin(session, users);
        return volunteers.allVolunteers().stream().map(VolunteerView::from).toList();
    }

    @DeleteMapping("/admin/volunteers/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeVolunteer(@PathVariable int id, HttpSession session) {
        AuthController.requireAdmin(session, users);
        volunteers.removeVolunteer(id);
    }

    @GetMapping(value = "/admin/volunteers/{id}/certificate", produces = MediaType.TEXT_PLAIN_VALUE)
    public String certificate(@PathVariable int id, HttpSession session) {
        AuthController.requireAdmin(session, users);
        return volunteers.certificate(id);
    }

    // Admin: tasks
    @GetMapping("/admin/volunteers/tasks")
    public List<VolunteerTask> allTasks(HttpSession session) {
        AuthController.requireAdmin(session, users);
        return volunteers.allTasks();
    }

    @PostMapping("/admin/volunteers/tasks")
    @ResponseStatus(HttpStatus.CREATED)
    public VolunteerTask createTask(@RequestBody TaskRequest req, HttpSession session) {
        AuthController.requireAdmin(session, users);
        VolunteerTask task = new VolunteerTask();
        copy(req, task);
        return volunteers.createTask(task);
    }

    @PutMapping("/admin/volunteers/tasks/{id}")
    public VolunteerTask updateTask(@PathVariable int id, @RequestBody TaskRequest req, HttpSession session) {
        AuthController.requireAdmin(session, users);
        VolunteerTask task = volunteers.getTask(id);
        copy(req, task);
        return volunteers.updateTask(task);
    }

    @DeleteMapping("/admin/volunteers/tasks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTask(@PathVariable int id, HttpSession session) {
        AuthController.requireAdmin(session, users);
        volunteers.deleteTask(id);
    }

    // volunteers who have the required skill and are not on the task yet
    @GetMapping("/admin/volunteers/tasks/{id}/matches")
    public List<VolunteerView> matches(@PathVariable int id, HttpSession session) {
        AuthController.requireAdmin(session, users);
        return volunteers.matchingVolunteers(id).stream().map(VolunteerView::from).toList();
    }

    @GetMapping("/admin/volunteers/tasks/{id}/volunteers")
    public List<VolunteerView> assigned(@PathVariable int id, HttpSession session) {
        AuthController.requireAdmin(session, users);
        return volunteers.volunteersOnTask(id).stream().map(VolunteerView::from).toList();
    }

    //admin actions

    @PostMapping("/admin/volunteers/tasks/{id}/assign")
    public VolunteerTask assign(@PathVariable int id, @RequestBody AssignRequest req, HttpSession session) {
        AuthController.requireAdmin(session, users);
        volunteers.assign(id, req.volunteerId());
        return volunteers.getTask(id);
    }

    @PostMapping("/admin/volunteers/tasks/{id}/unassign")
    public VolunteerTask unassign(@PathVariable int id, @RequestBody AssignRequest req, HttpSession session) {
        AuthController.requireAdmin(session, users);
        volunteers.unassign(id, req.volunteerId());
        return volunteers.getTask(id);
    }

    @PostMapping("/admin/volunteers/tasks/{id}/complete")
    public VolunteerTask complete(@PathVariable int id, HttpSession session) {
        AuthController.requireAdmin(session, users);
        volunteers.completeTask(id);
        return volunteers.getTask(id);
    }

    @PostMapping("/admin/volunteers/tasks/{id}/cancel")
    public VolunteerTask cancel(@PathVariable int id, HttpSession session) {
        AuthController.requireAdmin(session, users);
        volunteers.cancelTask(id);
        return volunteers.getTask(id);
    }

    @PostMapping("/admin/volunteers/hours")
    @ResponseStatus(HttpStatus.CREATED)
    public void logHours(@RequestBody HoursRequest req, HttpSession session) {
        AuthController.requireAdmin(session, users);
        volunteers.logHours(req.volunteerId(), req.taskId(), req.hours());
    }

    @PostMapping("/admin/volunteers/undo")
    public Map<String, Boolean> undo(HttpSession session) {
        AuthController.requireAdmin(session, users);
        return Map.of("undone", volunteers.undoLast());
    }

    // newest first
    @GetMapping("/admin/volunteers/history")
    public List<ActionLog> history(HttpSession session) {
        AuthController.requireAdmin(session, users);
        return volunteers.history();
    }

    // ------------------------------------------------------------------

    private static void copy(TaskRequest req, VolunteerTask task) {
        task.setTitle(req.title());
        task.setDescription(req.description());
        task.setRequiredSkill(req.requiredSkillId() == null ? null : new Skill(req.requiredSkillId(), null));
        task.setTaskDate(req.taskDate());
        task.setVolunteersNeeded(req.volunteersNeeded() == null ? 1 : req.volunteersNeeded());
        task.setEventId(req.eventId());
    }

    // errors handling
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> badRequest(IllegalArgumentException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", e.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, String>> conflict(IllegalStateException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", e.getMessage()));
    }
}
