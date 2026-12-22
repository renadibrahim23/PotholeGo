package com.community.strategy.notification;

import com.community.model.user.User;
import com.community.proxy.RateLimitedNotificationProxy;

import java.util.Map;

import org.springframework.stereotype.Component;

import com.community.repository.NotificationInboxRepository;
import com.community.repository.NotificationLogRepository;

// Strategy context. A Spring singleton, so the donation code and the admin
// panel share one sender (and therefore one active channel).
@Component
public class NotificationSender {
    // each real channel sits behind a rate-limiting proxy (Proxy pattern)
    private static final Map<String, NotificationStrategy> CHANNELS = Map.of(
            "email", new RateLimitedNotificationProxy(new EmailStrategy()),
            "sms", new RateLimitedNotificationProxy(new SMSStrategy()),
            "push", new RateLimitedNotificationProxy(new PushStrategy()));

    private volatile NotificationStrategy strategy = CHANNELS.get("email"); // default

    // every message is also kept in the user's in-app inbox (the bell), whatever the channel
    private final NotificationInboxRepository inbox;
    // and written to the notification log the admin panel shows
    private final NotificationLogRepository log;

    public NotificationSender(NotificationInboxRepository inbox, NotificationLogRepository log) {
        this.inbox = inbox;
        this.log = log;
    }

    public void setStrategy(NotificationStrategy s) {
        this.strategy = s;
    }

    // switch by name (email, sms, push); false if the name is unknown
    public boolean setChannel(String name) {
        NotificationStrategy s = name == null ? null : CHANNELS.get(name.trim().toLowerCase());
        if (s == null) {
            return false;
        }
        this.strategy = s;
        return true;
    }

    public String getChannel() {
        return channelName(strategy);
    }

    public boolean send(User to, String msg) {
        NotificationStrategy current = strategy;
        DeliveryResult result;
        try {
            result = current.send(to, msg);
        } catch (RuntimeException e) {
            result = new DeliveryResult(false, null, "Provider error: " + e.getMessage());
        }
        try {
            log.add(to.getId() > 0 ? to.getId() : null, to.getName(), channelName(current), msg,
                    result.success(), result.providerRef(), result.detail());
        } catch (RuntimeException e) {
            // logging must never stop a notification
            System.err.println("Could not write notification log: " + e.getMessage());
        }
        if (to.getId() > 0) {
            try {
                // the bell keeps every message; if the channel did not send it (e.g. the
                // rate-limit proxy refused it), say so next to the message
                String note = result.success() ? null
                        : "Not sent by " + channelName(current) + ": " + result.detail();
                inbox.add(to.getId(), msg, note);
            } catch (RuntimeException e) {
                // the channel message was already sent; a missing inbox entry must not fail the action
                System.err.println("Could not save in-app notification: " + e.getMessage());
            }
        }
        return result.success();
    }

    private static String channelName(NotificationStrategy s) {
        if (s instanceof RateLimitedNotificationProxy proxy) {
            s = proxy.getRealChannel(); // name the real channel, not the proxy
        }
        return s.getClass().getSimpleName().replace("Strategy", "");
    }
}
