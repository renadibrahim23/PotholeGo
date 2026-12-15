package com.community.command.volunteer;

import java.util.ArrayDeque;
import java.util.Deque;

import org.springframework.stereotype.Component;

// Invoker: runs commands and keeps a history stack for undo.
@Component
public class VolunteerCommandInvoker {
    private final Deque<VolunteerCommand> history = new ArrayDeque<>();

    public void run(VolunteerCommand cmd) {
        cmd.execute();
        history.push(cmd);
    }

    public boolean undoLast() {
        if (history.isEmpty()) {
            return false;
        }
        VolunteerCommand lastCommand = history.pop();
        lastCommand.undo();
        return true;
    }
}
