package com.community.command.volunteer;

import com.community.model.volunteer.VolunteerTask.Status;

// Concrete command
public class CompleteTaskCommand implements VolunteerCommand {
    private final VolunteerService receiver;
    private final int taskId;
    private Status previousStatus;

    public CompleteTaskCommand(VolunteerService receiver, int taskId) {
        this.receiver = receiver;
        this.taskId = taskId;
    }

    @Override
    public void execute() {
        previousStatus = receiver.getTaskStatus(taskId);
        receiver.complete(taskId);
    }

    @Override
    public void undo() {
        if (previousStatus != null) {
            receiver.setTaskStatus(taskId, previousStatus);
        }
    }
}
