package com.community.observer;

import com.community.model.user.Volunteer;
import com.community.model.volunteer.VolunteerTask;
import com.community.strategy.notification.NotificationSender;

public class VolunteerTaskSubscriber implements Subscriber {
    private final Volunteer volunteer;
    private final VolunteerTask task;
    private final NotificationSender sender;
    private final String change;   // what happened, e.g. "was updated"; null = report the new status

    public VolunteerTaskSubscriber(Volunteer volunteer, VolunteerTask task, NotificationSender sender) {
        this(volunteer, task, sender, null);
    }

    public VolunteerTaskSubscriber(Volunteer volunteer, VolunteerTask task, NotificationSender sender, String change) {
        this.volunteer = volunteer;
        this.task = task;
        this.sender = sender;
        this.change = change;
    }

    @Override
    public void update() {
        String what = change != null ? change : "is now " + message(task.getStatus());
        sender.send(volunteer, "The task \"" + task.getTitle() + "\" you are assigned to " + what);
    }

    private static String message(VolunteerTask.Status status) {
        switch (status) {
            case COMPLETED:
                return "completed. Thank you for your work!";
            case CANCELLED:
                return "cancelled.";
            case FULL:
                return "full: the whole team is ready.";
            default:
                return "open.";
        }
    }
}
