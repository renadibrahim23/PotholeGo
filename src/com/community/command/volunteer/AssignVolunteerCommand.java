package com.community.command.volunteer;

// Concrete command
public class AssignVolunteerCommand implements VolunteerCommand {
    private final VolunteerService receiver;
    private final int taskId;
    private final int volunteerId;

    public AssignVolunteerCommand(VolunteerService receiver, int taskId, int volunteerId) {
        this.receiver = receiver;
        this.taskId = taskId;
        this.volunteerId = volunteerId;
    }

    @Override
    public void execute() {
        receiver.assign(taskId, volunteerId);
    }

    @Override
    public void undo() {
        receiver.unassign(taskId, volunteerId);
    }

}
