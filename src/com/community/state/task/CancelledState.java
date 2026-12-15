package com.community.state.task;

import com.community.model.volunteer.VolunteerTask;
import com.community.model.volunteer.VolunteerTask.Status;

// Concrete state: task was cancelled; nothing can change
public class CancelledState implements TaskState {
    @Override
    public void assign(VolunteerTask task, int volunteerId) {
        throw new IllegalStateException("The task is cancelled, cannot assign new volunteers.");
    }

    @Override
    public void unassign(VolunteerTask task, int volunteerId) {
        throw new IllegalStateException("The task is cancelled, cannot unassign volunteers.");

    }

    @Override
    public void complete(VolunteerTask task) {
        throw new IllegalStateException("The task is cancelled, cannot be completed");
    }

    @Override
    public void cancel(VolunteerTask task) {
        throw new IllegalStateException("The task is cancelled already.");
    }

    @Override
    public Status getStatus() {
        return Status.CANCELLED;
    }
}
