package com.community.template;

import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

import com.community.model.donation.Donation;

public final class ReceiptDocumentGenerator extends DocumentGenerator {
    private static final String THICK = "=".repeat(40) + "\n";
    private static final String THIN = "-".repeat(40) + "\n";
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

    @Override
    protected String header(Map<String, Object> data) {
        Donation donation = (Donation) data.get("donation");
        return THICK
                + "            DONATION RECEIPT\n"
                + THICK
                + String.format(Locale.US, "Receipt No : #%06d%n", donation.getId())
                + String.format("Date       : %s%n", donation.getDate().format(DAY))
                + THIN;
    }

    @Override
    protected String body(Map<String, Object> data) {
        Donation donation = (Donation) data.get("donation");
        return String.format("Donor      : %s%n", donation.getDonor().getName())
                + String.format("Campaign   : %s%n", donation.getCampaign().getTitle())
                + String.format("Type       : %s%n", donation.getType().getName())
                + donation.getReceiptDetails();
    }

    @Override
    protected String footer(Map<String, Object> data) {
        return THIN
                + "    Thank you for your generosity!\n"
                + THICK;
    }
}
