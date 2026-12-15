package com.community.command.volunteer;

import com.community.model.volunteer.VolunteerTask.Status; //import the enum

// Receiver
public interface VolunteerService {
    void assign(int taskId, int volunteerId);
    void unassign(int taskId, int volunteerId);
    void complete(int taskId);
    void cancel(int taskId);
    int logHours(int volunteerId, Integer taskId, double hours);  // returns new log id
    void deleteHoursLog(int logId);
    void setTaskStatus(int taskId, Status status);
    Status getTaskStatus(int taskId);

}
