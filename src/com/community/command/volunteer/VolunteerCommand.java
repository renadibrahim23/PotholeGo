package com.community.command.volunteer;

// Command: every volunteer action the admin can run (and undo)
public interface VolunteerCommand {
    void execute();
    void undo();
}
