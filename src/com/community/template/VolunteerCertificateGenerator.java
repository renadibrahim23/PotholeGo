package com.community.template;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.community.model.volunteer.HoursLog;
import com.community.model.user.Volunteer;

public final class VolunteerCertificateGenerator extends DocumentGenerator {
    private static final String RULE = "=".repeat(56) + "\n";
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd MMMM yyyy", Locale.ENGLISH);

    @Override
    protected String header(Map<String, Object> data) {
        return RULE + "             CERTIFICATE OF VOLUNTEERING\n" + RULE;
    }

    @Override
    @SuppressWarnings("unchecked")
    protected String body(Map<String, Object> data) {
        Volunteer volunteer = (Volunteer) data.get("volunteer");
        List<HoursLog> hours = (List<HoursLog>) data.get("hours");

        StringBuilder text = new StringBuilder();
        text.append("This certifies that\n\n")
            .append("    ").append(volunteer.getName()).append("\n\n")
            .append("contributed ").append(String.format("%.1f", volunteer.getTotalHours()))
            .append(" hours of volunteer work to PotholeGo.\n\n");

        return text.toString();
    }

    @Override
    protected String footer(Map<String, Object> data) {
        return RULE
                + "Issued by PotholeGo on " + LocalDate.now().format(DATE) + "\n"
                + RULE;
    }
}
