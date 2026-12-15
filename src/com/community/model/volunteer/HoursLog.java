package com.community.model.volunteer;

import java.time.LocalDate;

// volunteer_hours table: hours a volunteer worked
public class HoursLog {
    private int id;
    private int volunteerId;
    private Integer taskId;     // null = general hours not tied to a task
    private double hours;
    private LocalDate workDate;

    public HoursLog(int id, int volunteerId, Integer taskId, double hours, LocalDate workDate) {
        if (hours <= 0) {
            throw new IllegalArgumentException("Hours must be positive");
        }
        this.id = id;
        this.volunteerId = volunteerId;
        this.taskId = taskId;
        this.hours = hours;
        this.workDate = workDate;
    }

    public int getId() {
        return id;
    }

    public int getVolunteerId() {
        return volunteerId;
    }

    public Integer getTaskId() {
        return taskId;
    }

    public double getHours() {
        return hours;
    }

    public LocalDate getWorkDate() {
        return workDate;
    }

    public void setId(int id) {
        this.id = id;
    }
}
