package com.community.controller;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.community.model.notification.InboxMessage;
import com.community.model.user.User;
import com.community.repository.NotificationInboxRepository;
import com.community.repository.UserRepository;

import jakarta.servlet.http.HttpSession;

// The logged-in user's own notifications (the bell tab)
@RestController
@RequestMapping("/api/inbox")
public class InboxController {
    private final NotificationInboxRepository inbox;
    private final UserRepository users;

    public InboxController(NotificationInboxRepository inbox, UserRepository users) {
        this.inbox = inbox;
        this.users = users;
    }

    @GetMapping
    public List<InboxMessage> mine(HttpSession session) {
        User user = AuthController.requireUser(session, users);
        return inbox.findForUser(user.getId());
    }

    @GetMapping("/unread-count")
    public Map<String, Integer> unread(HttpSession session) {
        User user = AuthController.requireUser(session, users);
        return Map.of("unread", inbox.unreadCount(user.getId()));
    }

    @PostMapping("/read")
    public Map<String, Integer> markRead(HttpSession session) {
        User user = AuthController.requireUser(session, users);
        inbox.markAllRead(user.getId());
        return Map.of("unread", 0);
    }
}
