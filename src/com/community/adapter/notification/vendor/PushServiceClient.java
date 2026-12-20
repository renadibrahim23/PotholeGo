package com.community.adapter.notification.vendor;

import java.util.Map;
import java.util.UUID;

// Adaptee: simulates a push service's SDK. It targets a device token and takes a title plus
// a data map, and answers with an acknowledgement.
public class PushServiceClient {
    public record Ack(boolean delivered, String id, String error) {
    }

    public Ack pushToDevice(String deviceToken, String title, Map<String, String> data) {
        if (deviceToken == null || deviceToken.isBlank()) {
            return new Ack(false, null, "No device token");
        }
        System.out.println("[PUSH to " + deviceToken + "] " + title + ": " + data.get("body"));
        return new Ack(true, "PSH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(), null);
    }
}
