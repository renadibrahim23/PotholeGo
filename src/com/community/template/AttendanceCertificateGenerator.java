package com.community.template;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

import com.community.model.event.Event;
import com.community.model.event.EventRegistration;

public final class AttendanceCertificateGenerator extends DocumentGenerator {
    private static final String RULE = "=".repeat(56) + "\n";
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd MMMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.ENGLISH);

    @Override
    protected String header(Map<String, Object> data) {
        return RULE + "             CERTIFICATE OF ATTENDANCE\n" + RULE;
    }

    @Override
    protected String body(Map<String, Object> data) {
        Event event = (Event) data.get("event");
        EventRegistration registration = (EventRegistration) data.get("registration");
        String attendeeName = (String) data.get("attendeeName");
        return "This certifies that\n\n"
                + "    " + attendeeName + "\n\n"
                + "attended \"" + event.getTitle() + "\" on "
                + event.getStartsAt().format(DATE) + " at " + event.getLocation() + ".\n"
                + "Attendance recorded: " + registration.getCheckedInAt().format(DATE_TIME) + "\n";
    }

    @Override
    protected String footer(Map<String, Object> data) {
        return RULE
                + "Issued by PotholeGo on " + LocalDate.now().format(DATE) + "\n"
                + RULE;
    }
}
