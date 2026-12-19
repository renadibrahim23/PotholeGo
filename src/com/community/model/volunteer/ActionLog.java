package com.community.model.volunteer;

import java.time.LocalDateTime;

// One admin action in the volunteer module, shown in the admin history.
public class ActionLog {
    public enum Action { ASSIGN, UNASSIGN, LOG_HOURS, COMPLETE_TASK, CANCEL_TASK }

    private final Action action;
    private final Integer taskId;
    private final Integer volunteerId;
    private final LocalDateTime time = LocalDateTime.now();
    private boolean undone;
    private boolean undoFailed;   // undo was tried but the data had changed since

    public ActionLog(Action action, Integer taskId, Integer volunteerId) {
        this.action = action;
        this.taskId = taskId;
        this.volunteerId = volunteerId;
    }

    public Action getAction() {
        return action;
    }

    public Integer getTaskId() {
        return taskId;
    }

    public Integer getVolunteerId() {
        return volunteerId;
    }

    public LocalDateTime getTime() {
        return time;
    }

    public boolean isUndone() {
        return undone;
    }

    public void markUndone() {
        this.undone = true;
    }

    public boolean isUndoFailed() {
        return undoFailed;
    }

    public void markUndoFailed() {
        this.undoFailed = true;
    }
}
