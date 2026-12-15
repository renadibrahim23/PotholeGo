package com.community.state.task;

import com.community.model.volunteer.VolunteerTask;
import com.community.model.volunteer.VolunteerTask.Status;

// Concrete state: every place is taken
public class FullState implements TaskState {

    @Override
    public void assign(VolunteerTask task, int volunteerId) {
        throw new IllegalStateException("The task is full, cannot assign new volunteers.");
    }

    @Override
    public void unassign(VolunteerTask task, int volunteerId) {
        if (!task.getAssignedVolunteerIds().remove(Integer.valueOf(volunteerId))) {
            throw new IllegalStateException("Volunteer is not assigned to this task");
        }
        task.setState(new OpenState());
    }

    @Override
    public void complete(VolunteerTask task) {
        task.setState(new CompletedState());
    }

    @Override
    public void cancel(VolunteerTask task) {
        task.setState(new CancelledState());
    }

    @Override
    public Status getStatus() {
        return Status.FULL;
    }
}
