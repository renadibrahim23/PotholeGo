package com.community.state.task;

import com.community.model.volunteer.VolunteerTask;
import com.community.model.volunteer.VolunteerTask.Status;

// State: what a task is allowed to do depends on its current state
public interface TaskState {
    void assign(VolunteerTask task, int volunteerId);
    void unassign(VolunteerTask task, int volunteerId);
    void complete(VolunteerTask task);
    void cancel(VolunteerTask task);
    Status getStatus();
}
