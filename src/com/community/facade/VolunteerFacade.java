package com.community.facade;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.community.command.volunteer.AssignVolunteerCommand;
import com.community.command.volunteer.CancelTaskCommand;
import com.community.command.volunteer.CompleteTaskCommand;
import com.community.command.volunteer.LogHoursCommand;
import com.community.command.volunteer.UnassignVolunteerCommand;
import com.community.command.volunteer.VolunteerCommand;
import com.community.command.volunteer.VolunteerCommandInvoker;
import com.community.model.lookup.Skill;
import com.community.model.user.Volunteer;
import com.community.model.volunteer.ActionLog;
import com.community.model.volunteer.ActionLog.Action;
import com.community.model.volunteer.HoursLog;
import com.community.model.volunteer.VolunteerTask;
import com.community.observer.VolunteerTaskPublisher;
import com.community.observer.VolunteerTaskSubscriber;
import com.community.repository.VolunteerRepository;
import com.community.strategy.notification.NotificationSender;
import com.community.template.VolunteerCertificateGenerator;

// Facade: one simple entry point for the volunteer module
// The controller only talks to this class
@Service
public class VolunteerFacade {
    private final VolunteerRepository repository;
    private final VolunteerCommandInvoker invoker;
    private final NotificationSender notifications;
    private final List<ActionLog> history = new ArrayList<>();

    public VolunteerFacade(VolunteerRepository repository, VolunteerCommandInvoker invoker,
                           NotificationSender notifications) {
        this.repository = repository;
        this.invoker = invoker;
        this.notifications = notifications;
    }

    // Volunteers and skills

    public Volunteer register(int userId, String phone, String availability, List<Integer> skillIds) {
        if (repository.isVolunteer(userId)) {
            throw new IllegalStateException("You are already registered as a volunteer");
        }
        repository.register(userId, phone, availability);
        if (skillIds != null) {
            for (int skillId : skillIds) {
                repository.addSkill(userId, skillId);
            }
        }
        return getVolunteer(userId);
    }

    public Volunteer updateProfile(int volunteerId, String phone, String availability) {
        Volunteer v = getVolunteer(volunteerId);
        v.setPhone(phone);
        v.setAvailability(availability);
        repository.update(v);
        return v;
    }

    public void addSkill(int volunteerId, int skillId) {
        getVolunteer(volunteerId);
        repository.addSkill(volunteerId, skillId);
    }

    public void removeSkill(int volunteerId, int skillId) {
        repository.removeSkill(volunteerId, skillId);
    }

    public void removeVolunteer(int volunteerId) {
        repository.delete(volunteerId);
    }

    public Volunteer getVolunteer(int volunteerId) {
        return repository.findById(volunteerId)
                .orElseThrow(() -> new IllegalArgumentException("No volunteer with id " + volunteerId));
    }

    public boolean isVolunteer(int userId) {
        return repository.isVolunteer(userId);
    }

    public List<Volunteer> allVolunteers() {
        return repository.findAll();
    }

    public List<Skill> allSkills() {
        return repository.findAllSkills();
    }

    // Tasks

    public VolunteerTask createTask(VolunteerTask task) {
        if (task.getTitle() == null || task.getTitle().isBlank()) {
            throw new IllegalArgumentException("Task title is required");
        }
        if (task.getVolunteersNeeded() < 1) {
            throw new IllegalArgumentException("A task needs at least one volunteer");
        }
        checkEvent(task);
        return repository.createTask(task);
    }

    // a task may belong to an event: it must exist and not be cancelled;
    // a task with no date of its own takes the event's date
    private void checkEvent(VolunteerTask task) {
        if (task.getEventId() == null) {
            return;
        }
        VolunteerRepository.EventInfo event = repository.findEvent(task.getEventId())
                .orElseThrow(() -> new IllegalArgumentException("No event with id " + task.getEventId()));
        if ("CANCELLED".equals(event.status())) {
            throw new IllegalArgumentException("The event \"" + event.title() + "\" is cancelled");
        }
        if (task.getTaskDate() == null) {
            task.setTaskDate(event.date());
        }
        task.setEventTitle(event.title());
    }

    // edits the details; the status only changes through the actions (State pattern)
    public VolunteerTask updateTask(VolunteerTask task) {
        VolunteerTask.Status status = getTask(task.getId()).getStatus();
        if (status == VolunteerTask.Status.COMPLETED || status == VolunteerTask.Status.CANCELLED) {
            throw new IllegalStateException("A completed or cancelled task cannot be edited");
        }
        if (task.getVolunteersNeeded() < task.getAssignedVolunteerIds().size()) {
            throw new IllegalArgumentException("The task already has " + task.getAssignedVolunteerIds().size()
                    + " volunteers; unassign some before lowering the number needed");
        }
        checkEvent(task);
        // changing the number needed can fill or free places: keep OPEN / FULL correct
        task.setStatus(task.isFull() ? VolunteerTask.Status.FULL : VolunteerTask.Status.OPEN);
        VolunteerTask saved = repository.updateTask(task);
        notifyTeam(task.getId(), "was updated"
                + (task.getTaskDate() == null ? "." : " (date: " + task.getTaskDate() + ")."));
        return saved;
    }

    public void deleteTask(int taskId) {
        // tell the team first: deleting the task also removes their assignments
        notifyTeam(taskId, "has been deleted.");
        repository.deleteTask(taskId);
    }

    public VolunteerTask getTask(int taskId) {
        return repository.findTask(taskId)
                .orElseThrow(() -> new IllegalArgumentException("No task with id " + taskId));
    }

    public List<VolunteerTask> allTasks() {
        return repository.findAllTasks();
    }

    public List<VolunteerTask> myTasks(int volunteerId) {
        return repository.findTasksForVolunteer(volunteerId);
    }

    // skill-based assignment
    public List<Volunteer> matchingVolunteers(int taskId) {
        return repository.findMatchingVolunteers(taskId);
    }

    public List<Volunteer> volunteersOnTask(int taskId) {
        return repository.findByTask(taskId);
    }

    // Admin actions (through command pattern)

    public synchronized void assign(int taskId, int volunteerId) {
        Volunteer volunteer = getVolunteer(volunteerId);
        VolunteerTask task = getTask(taskId);
        if (task.getRequiredSkill() != null && !volunteer.hasSkill(task.getRequiredSkill().getId())) {
            throw new IllegalStateException(volunteer.getName() + " does not have the skill \""
                    + task.getRequiredSkill().getName() + "\" this task needs");
        }
        run(new AssignVolunteerCommand(repository, taskId, volunteerId),
                new ActionLog(Action.ASSIGN, taskId, volunteerId));
        notifications.send(volunteer, "You have been assigned to the task \"" + task.getTitle() + "\""
                + (task.getTaskDate() == null ? "" : " on " + task.getTaskDate()) + ".");
        if (getTask(taskId).getStatus() == VolunteerTask.Status.FULL) {
            notifyTeam(taskId, null);
        }
    }

    public synchronized void logHours(int volunteerId, Integer taskId, double hours) {
        getVolunteer(volunteerId);
        if (taskId != null) {
            VolunteerTask task = getTask(taskId);
            if (!task.getAssignedVolunteerIds().contains(volunteerId)) {
                throw new IllegalStateException("This volunteer is not assigned to that task");
            }
            if (task.getStatus() == VolunteerTask.Status.CANCELLED) {
                throw new IllegalStateException("Hours cannot be logged on a cancelled task");
            }
        }
        run(new LogHoursCommand(repository, volunteerId, taskId, hours),
                new ActionLog(Action.LOG_HOURS, taskId, volunteerId));
        notifications.send(getVolunteer(volunteerId), String.format("%.1f volunteer hours were logged for you", hours)
                + (taskId == null ? "." : " on the task \"" + getTask(taskId).getTitle() + "\"."));
    }

    public synchronized void unassign(int taskId, int volunteerId) {
        Volunteer volunteer = getVolunteer(volunteerId);
        VolunteerTask task = getTask(taskId);
        run(new UnassignVolunteerCommand(repository, taskId, volunteerId),
                new ActionLog(Action.UNASSIGN, taskId, volunteerId));
        notifications.send(volunteer, "You have been removed from the task \"" + task.getTitle() + "\".");
    }

    public synchronized void completeTask(int taskId) {
        run(new CompleteTaskCommand(repository, taskId),
                new ActionLog(Action.COMPLETE_TASK, taskId, null));
        notifyTeam(taskId, null);
    }

    public synchronized void cancelTask(int taskId) {
        run(new CancelTaskCommand(repository, taskId),
                new ActionLog(Action.CANCEL_TASK, taskId, null));
        notifyTeam(taskId, null);
    }

    // Observer: every volunteer on the task subscribes, then all are told the new status
    // change = what happened ("was updated"); null = tell them the task's new status
    private void notifyTeam(int taskId, String change) {
        VolunteerTask task = getTask(taskId);    // reloaded, so it has the new status
        VolunteerTaskPublisher publisher = new VolunteerTaskPublisher();
        for (Volunteer v : repository.findByTask(taskId)) {
            publisher.subscribe(new VolunteerTaskSubscriber(v, task, notifications, change));
        }
        publisher.notifySubscribers();
    }

    public synchronized boolean undoLast() {
        RuntimeException failure = null;
        try {
            if (!invoker.undoLast()) {
                return false;
            }
        } catch (RuntimeException e) {
            // e.g. the task was deleted since: the invoker already removed the command,
            // so the history entry is closed too, to keep the two lists in step
            failure = e;
        }
        ActionLog undoneEntry = null;
        for (int i = history.size() - 1; i >= 0; i--) {
            ActionLog entry = history.get(i);
            if (!entry.isUndone() && !entry.isUndoFailed()) {
                if (failure == null) {
                    entry.markUndone();
                    undoneEntry = entry;
                } else {
                    entry.markUndoFailed();
                }
                break;
            }
        }
        if (failure != null) {
            throw new IllegalStateException("The last action could not be undone: " + failure.getMessage(), failure);
        }
        if (undoneEntry != null) {
            notifyUndo(undoneEntry);
        }
        return true;
    }

    // tells the volunteers whose task changed back, so they do not keep an old message
    private void notifyUndo(ActionLog entry) {
        switch (entry.getAction()) {
            case ASSIGN:
                // only the removed volunteer is affected
                repository.findById(entry.getVolunteerId()).ifPresent(v -> notifications.send(v,
                        "You are no longer assigned to the task \"" + getTask(entry.getTaskId()).getTitle()
                                + "\" (the assignment was undone)."));
                break;
            case UNASSIGN:
                repository.findById(entry.getVolunteerId()).ifPresent(v -> notifications.send(v,
                        "You have been assigned again to the task \"" + getTask(entry.getTaskId()).getTitle()
                                + "\" (the removal was undone)."));
                break;
            case LOG_HOURS:
                repository.findById(entry.getVolunteerId()).ifPresent(v -> notifications.send(v,
                        "A volunteer hours entry logged for you was removed (undone)."));
                break;
            case COMPLETE_TASK:
            case CANCEL_TASK:
                // the task is back to OPEN or FULL: the whole team gets the new status
                notifyTeam(entry.getTaskId(), null);
                break;
            default:
                break;
        }
    }

    public synchronized List<ActionLog> history() {
        List<ActionLog> copy = new ArrayList<>(history);
        java.util.Collections.reverse(copy);
        return copy;
    }

    // runs the command and logs it only if it succeeded
    private void run(VolunteerCommand command, ActionLog entry) {
        invoker.run(command);
        history.add(entry);
    }

    // Hours and certificate (Template Method)

    public List<HoursLog> hours(int volunteerId) {
        return repository.findHours(volunteerId);
    }

    public String certificate(int volunteerId) {
        Volunteer volunteer = getVolunteer(volunteerId);
        if (volunteer.getTotalHours() <= 0) {
            throw new IllegalStateException("No volunteer hours logged yet");
        }
        List<HoursLog> logs = repository.findHours(volunteerId);
        return new VolunteerCertificateGenerator().generate(Map.of("volunteer", volunteer, "hours", logs));
    }
}
