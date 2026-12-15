package com.community.model.volunteer;

import java.time.LocalDate;

// task_assignments table: one volunteer assigned to one task
public class TaskAssignment {
    private int taskId;
    private int volunteerId;
    private LocalDate assignedAt;

    public TaskAssignment(int taskId, int volunteerId, LocalDate assignedAt) {
        this.taskId = taskId;
        this.volunteerId = volunteerId;
        this.assignedAt = assignedAt;
    }

    public int getTaskId() {
        return taskId;
    }

    public int getVolunteerId() {
        return volunteerId;
    }

    public LocalDate getAssignedAt() {
        return assignedAt;
    }
}
