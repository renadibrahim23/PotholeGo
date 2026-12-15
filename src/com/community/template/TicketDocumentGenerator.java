package com.community.template;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

import com.community.model.event.Event;
import com.community.model.event.EventRegistration;

public final class TicketDocumentGenerator extends DocumentGenerator {
    private static final String RULE = "=".repeat(48) + "\n";
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.ENGLISH);

    @Override
    protected String header(Map<String, Object> data) {
        return RULE + "                 EVENT TICKET\n" + RULE;
    }

    @Override
    protected String body(Map<String, Object> data) {
        Event event = (Event) data.get("event");
        EventRegistration registration = (EventRegistration) data.get("registration");
        String attendeeName = (String) data.get("attendeeName");
        StringBuilder document = new StringBuilder()
                .append(String.format(Locale.US, "Registration No : #%06d%n", registration.getId()))
                .append("Attendee        : ").append(attendeeName).append('\n')
                .append("Event           : ").append(event.getTitle()).append('\n')
                .append("Starts          : ").append(event.getStartsAt().format(DATE_TIME)).append('\n')
                .append("Location        : ").append(event.getLocation()).append('\n')
                .append("Status          : ").append(event.getStatus()).append('\n')
                .append("Registered      : ").append(registration.getRegisteredAt().format(DATE_TIME)).append('\n');
        if (registration.getAmountPaid() > 0) {
            document.append(String.format(Locale.US, "Amount paid     : EGP %.2f%n", registration.getAmountPaid()))
                    .append("Payment method  : ").append(registration.getPaymentMethod()).append('\n')
                    .append("Payment ref     : ").append(registration.getPaymentReference()).append('\n');
        } else {
            document.append("Registration    : Free\n");
        }
        return document.toString();
    }

    @Override
    protected String footer(Map<String, Object> data) {
        return RULE + "Present this registration at the attendee desk.\n" + RULE;
    }
}
