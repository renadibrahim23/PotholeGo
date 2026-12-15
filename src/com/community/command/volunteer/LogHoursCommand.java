package com.community.command.volunteer;

// Concrete command
public class LogHoursCommand implements VolunteerCommand {
    private final VolunteerService receiver;
    private final int volunteerId;
    private final Integer taskId;
    private final double hours;
    private Integer logId;

    public LogHoursCommand(VolunteerService receiver, int volunteerId, Integer taskId, double hours){
        this.receiver = receiver;
        this.volunteerId = volunteerId;
        this.taskId = taskId;
        this.hours = hours;
    }

    @Override
    public void execute(){
        logId = receiver.logHours(volunteerId, taskId, hours);
    }

    @Override
    public void undo(){
        if(logId != null)
            receiver.deleteHoursLog(logId);
        logId = null;
    }


}
