import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import com.community.model.user.Resident;
import com.community.model.user.User;
import com.community.proxy.RateLimitedNotificationProxy;
import com.community.strategy.notification.DeliveryResult;
import com.community.strategy.notification.NotificationStrategy;

// Stand-alone check of the Proxy pattern (no database, no real email).
// Run from the PotholeGo folder after compiling:
//   java -cp target/classes docs/proxy-test/RateLimitProxyCheck.java
public class RateLimitProxyCheck {

    static int failures = 0;

    static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    static User user(int id, String name) {
        Resident u = new Resident();
        u.setId(id);
        u.setName(name);
        return u;
    }

    public static void main(String[] args) {
        // the real subject: a fake channel that only counts how often it was really called
        AtomicInteger realCalls = new AtomicInteger();
        NotificationStrategy fakeEmail = (to, msg) -> {
            realCalls.incrementAndGet();
            return new DeliveryResult(true, "ref-" + realCalls.get(), "sent");
        };
        // a clock we can move forward by hand
        AtomicLong now = new AtomicLong(0);

        NotificationStrategy proxy = new RateLimitedNotificationProxy(fakeEmail, 3, 60_000, now::get);
        User sara = user(6, "sara");
        User esraa = user(7, "esraa");

        // 1. the first 3 messages to one user go through
        for (int i = 1; i <= 3; i++) {
            check("message " + i + " to sara is sent", proxy.send(sara, "hi " + i).success());
        }
        check("the real channel was called 3 times", realCalls.get() == 3);

        // 2. the 4th within the same minute is refused, and the real channel is NOT called
        DeliveryResult fourth = proxy.send(sara, "hi 4");
        check("message 4 to sara is refused", !fourth.success());
        check("the refusal says why: " + fourth.detail(), fourth.detail().startsWith("Rate limit"));
        check("the real channel was still called only 3 times", realCalls.get() == 3);

        // 3. the limit is per user: another user is not affected
        check("a message to esraa is still sent", proxy.send(esraa, "hello").success());

        // 4. after the minute has passed, sara can receive messages again
        now.set(60_000);
        check("after one minute, sara gets a message again", proxy.send(sara, "hi again").success());

        // 5. a sliding window: half a minute later she already has 1 recent message, so 2 more fit, not 3
        now.set(90_000);
        check("90 s: message is sent (2 in the window)", proxy.send(sara, "a").success());
        check("90 s: message is sent (3 in the window)", proxy.send(sara, "b").success());
        check("90 s: the next one is refused (window full)", !proxy.send(sara, "c").success());

        System.out.println(failures == 0 ? "\nALL CHECKS PASSED" : "\n" + failures + " CHECK(S) FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }
}
