package com.community.command.volunteer;

// Concrete command: removes one volunteer from one task. The task's State decides if this is allowed.
// The opposite of AssignVolunteerCommand: undo assigns the volunteer again.
public class UnassignVolunteerCommand implements VolunteerCommand {
    private final VolunteerService receiver;
    private final int taskId;
    private final int volunteerId;

    public UnassignVolunteerCommand(VolunteerService receiver, int taskId, int volunteerId) {
        this.receiver = receiver;
        this.taskId = taskId;
        this.volunteerId = volunteerId;
    }

    @Override
    public void execute() {
        receiver.unassign(taskId, volunteerId);
    }

    @Override
    public void undo() {
        receiver.assign(taskId, volunteerId);
    }
}
