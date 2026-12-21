package com.community.model.volunteer;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.community.model.lookup.Skill;
import com.community.state.task.OpenState;
import com.community.state.task.FullState;
import com.community.state.task.CancelledState;
import com.community.state.task.CompletedState;
import com.community.state.task.TaskState;

// volunteer_tasks table: work that needs volunteers
//it is also the context in the state pattern

public class VolunteerTask {
    private int id;
    private String title;
    private String description;
    private Skill requiredSkill;      // null = any volunteer can do it
    private LocalDate taskDate;
    private int volunteersNeeded = 1;
    private List<Integer> assignedVolunteerIds = new ArrayList<>();
    private Integer eventId;          // null = not part of an event
    private String eventTitle;        // read-only, filled when loaded
    public enum Status {OPEN, FULL, COMPLETED, CANCELLED}
    private Status status = Status.OPEN;

    //state pattern
    private TaskState state = new OpenState();

    //all state classes call this function to switch states
    public void setState(TaskState s) {
        this.state = s;
        this.status = s.getStatus();
    }

    public void assign(int volunteerId){
        state.assign(this, volunteerId);
    }

    public void unassign(int volunteerId){
        state.unassign(this, volunteerId);
    }

    public void complete(){
        state.complete(this);
    }

    public void cancel(){
        state.cancel(this);
    }

    public void setStatus(Status status) {
        switch (status) {
            case OPEN:
                setState(new OpenState());
                break;
            case FULL:
                setState(new FullState());
                break;
            case COMPLETED:
                setState(new CompletedState());
                break;
            case CANCELLED:
                setState(new CancelledState());
                break;
        }
    }




    public boolean isFull() {
        return assignedVolunteerIds.size() >= volunteersNeeded;
    }

    public int getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public Skill getRequiredSkill() {
        return requiredSkill;
    }

    public LocalDate getTaskDate() {
        return taskDate;
    }

    public int getVolunteersNeeded() {
        return volunteersNeeded;
    }

    public Status getStatus() {
        return status;
    }

    public List<Integer> getAssignedVolunteerIds() {
        return assignedVolunteerIds;
    }

    public void setId(int id) {
        this.id = id;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public void setRequiredSkill(Skill requiredSkill) {
        this.requiredSkill = requiredSkill;
    }

    public void setTaskDate(LocalDate taskDate) {
        this.taskDate = taskDate;
    }

    public void setVolunteersNeeded(int volunteersNeeded) {
        this.volunteersNeeded = volunteersNeeded;
    }


    public Integer getEventId() {
        return eventId;
    }

    public void setEventId(Integer eventId) {
        this.eventId = eventId;
    }

    public String getEventTitle() {
        return eventTitle;
    }

    public void setEventTitle(String eventTitle) {
        this.eventTitle = eventTitle;
    }

    public void setAssignedVolunteerIds(List<Integer> assignedVolunteerIds) {
        this.assignedVolunteerIds = assignedVolunteerIds;
    }
}
