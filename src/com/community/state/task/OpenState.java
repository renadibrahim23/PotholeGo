package com.community.state.task;

import com.community.model.volunteer.VolunteerTask;
import com.community.model.volunteer.VolunteerTask.Status;

// Concrete state: the task still has free places
public class OpenState implements TaskState {

    @Override
    public void assign(VolunteerTask task, int volunteerId) {
        if (task.getAssignedVolunteerIds().contains(volunteerId)) {
            throw new IllegalStateException("Volunteer is already assigned to this task");
        }
        task.getAssignedVolunteerIds().add(volunteerId);

        if (task.isFull()) {
            task.setState(new FullState());
        }
    }

    @Override
    public void unassign(VolunteerTask task, int volunteerId) {
        if (!task.getAssignedVolunteerIds().remove(Integer.valueOf(volunteerId))) {
            throw new IllegalStateException("Volunteer is not assigned to this task");
        }
    }

    @Override
    public void complete(VolunteerTask task) {
        throw new IllegalStateException("Task is not full yet, it cannot be completed");
    }

    @Override
    public void cancel(VolunteerTask task) {
        task.setState(new CancelledState());
    }

    @Override
    public Status getStatus() {
        return Status.OPEN;
    }
}
