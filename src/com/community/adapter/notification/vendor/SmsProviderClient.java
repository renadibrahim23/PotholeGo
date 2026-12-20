package com.community.adapter.notification.vendor;

import java.util.UUID;

// Adaptee: simulates an SMS provider's SDK. It wants a sender id and a phone number
// (msisdn) and answers with a status string such as QUEUED or REJECTED.
public class SmsProviderClient {
    public record Reply(String status, String id, String reason) {
    }

    public Reply submitSms(String senderId, String msisdn, String text) {
        if (msisdn == null || msisdn.isBlank()) {
            return new Reply("REJECTED", null, "No destination number");
        }
        System.out.println("[SMS to " + msisdn + "] " + text);
        return new Reply("QUEUED", "SMS-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(), null);
    }
}
