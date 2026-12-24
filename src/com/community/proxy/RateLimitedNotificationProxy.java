package com.community.proxy;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.function.LongSupplier;

import com.community.model.user.User;
import com.community.strategy.notification.DeliveryResult;
import com.community.strategy.notification.NotificationStrategy;

// Proxy pattern (protection proxy).
// Subject:     NotificationStrategy
// RealSubject: EmailStrategy, SMSStrategy, PushStrategy
// Proxy:       this class. It has the same interface as the real channel, holds it,
//              and decides whether a call may reach it: one user may get at most
//              `limit` messages in any `windowMillis` window; extra ones are refused
//              without contacting the real channel (no email / SMS / push is sent).
// NotificationSender cannot tell the proxy from the real channel.
public class RateLimitedNotificationProxy implements NotificationStrategy {

    public static final int DEFAULT_LIMIT = 3;
    public static final long DEFAULT_WINDOW_MILLIS = 5 * 60_000; // 5 minutes

    private final NotificationStrategy realChannel;
    private final int limit;
    private final long windowMillis;
    private final LongSupplier clock;   // the time source; replaceable so a test can move time forward

    // send times per user id, oldest first
    private final Map<Integer, Deque<Long>> sentAt = new HashMap<>();

    public RateLimitedNotificationProxy(NotificationStrategy realChannel) {
        this(realChannel, DEFAULT_LIMIT, DEFAULT_WINDOW_MILLIS, System::currentTimeMillis);
    }

    public RateLimitedNotificationProxy(NotificationStrategy realChannel, int limit, long windowMillis,
                                        LongSupplier clock) {
        this.realChannel = realChannel;
        this.limit = limit;
        this.windowMillis = windowMillis;
        this.clock = clock;
    }

    @Override
    public DeliveryResult send(User to, String msg) {
        if (!allow(to.getId())) {
            // refused by the proxy: the real channel is never called
            return new DeliveryResult(false, null,
                    "Rate limit: at most " + limit + " messages every "
                            + windowMillis / 60_000 + " minute(s) to the same user");
        }
        return realChannel.send(to, msg);
    }

    // true if this user is still under the limit; records the send if so
    private synchronized boolean allow(int userId) {
        long now = clock.getAsLong();
        Deque<Long> times = sentAt.computeIfAbsent(userId, id -> new ArrayDeque<>());
        // forget sends that are older than the window
        while (!times.isEmpty() && now - times.peekFirst() >= windowMillis) {
            times.pollFirst();
        }
        if (times.size() >= limit) {
            return false;
        }
        times.addLast(now);
        return true;
    }

    // the wrapped channel, so NotificationSender can still show "Email", "SMS" or "Push"
    public NotificationStrategy getRealChannel() {
        return realChannel;
    }
}
