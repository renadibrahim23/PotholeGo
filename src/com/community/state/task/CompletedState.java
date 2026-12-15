package com.community.state.task;

import com.community.model.volunteer.VolunteerTask;
import com.community.model.volunteer.VolunteerTask.Status;

// Concrete state: task is done; nothing can change
public class CompletedState implements TaskState {
    @Override
    public void assign(VolunteerTask task, int volunteerId) {
        throw new IllegalStateException("The task is completed already, cannot assign new volunteers.");
    }

    @Override
    public void unassign(VolunteerTask task, int volunteerId) {
        throw new IllegalStateException("The task is completed already, cannot unassign volunteers.");

    }

    @Override
    public void complete(VolunteerTask task) {
        throw new IllegalStateException("The task is completed already.");
    }

    @Override
    public void cancel(VolunteerTask task) {
        throw new IllegalStateException("The task is completed already, cannot be cancelled.");
    }

    @Override
    public Status getStatus() {
        return Status.COMPLETED;
    }
}
