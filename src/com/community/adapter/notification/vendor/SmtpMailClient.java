package com.community.adapter.notification.vendor;

import java.util.UUID;

// Adaptee: simulates a mail provider's SDK. It wants a from/to address, a subject and an
// HTML body, and answers with a receipt object.
public class SmtpMailClient {
    public record Receipt(boolean accepted, String messageId, String error) {
    }

    public Receipt sendMail(String fromAddress, String toAddress, String subject, String htmlBody) {
        if (toAddress == null || !toAddress.contains("@")) {
            return new Receipt(false, null, "Invalid recipient address");
        }
        System.out.println("[EMAIL to " + toAddress + "] " + subject + ": " + htmlBody);
        return new Receipt(true, "<" + UUID.randomUUID() + "@mail.potholego.sim>", null);
    }
}
