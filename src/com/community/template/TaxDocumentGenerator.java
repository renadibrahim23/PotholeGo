package com.community.template;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.community.model.donation.CheckDonation;
import com.community.model.donation.Donation;
import com.community.model.donation.InKindDonation;
import com.community.model.donation.OnlineDonation;
import com.community.model.user.User;

public final class TaxDocumentGenerator extends DocumentGenerator {
    private static final double TAX_RATE = 0.14;
    private static final String THICK = "=".repeat(40) + "\n";
    private static final String THIN = "-".repeat(40) + "\n";
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

    @Override
    protected String header(Map<String, Object> data) {
        User user = (User) data.get("user");
        int year = (Integer) data.get("year");
        return THICK
                + "        ANNUAL TAX STATEMENT " + year + "\n"
                + THICK
                + "Donor      : " + user.getName() + "\n"
                + "Email      : " + user.getEmail() + "\n"
                + "Issued     : " + LocalDate.now().format(DAY) + "\n"
                + THIN;
    }

    @Override
    protected String body(Map<String, Object> data) {
        int year = (Integer) data.get("year");
        List<Donation> donations = donations(data);
        List<Donation> inYear = donations.stream()
                .filter(donation -> donation.getDate().getYear() == year)
                .sorted(Comparator.comparing(Donation::getDate).thenComparingInt(Donation::getId))
                .toList();
        List<Donation> taxed = inYear.stream()
                .filter(donation -> !(donation instanceof InKindDonation))
                .toList();
        List<Donation> inKind = inYear.stream()
                .filter(donation -> donation instanceof InKindDonation)
                .toList();
        double donated = taxed.stream().mapToDouble(Donation::getAmount).sum();
        double tax = donated * TAX_RATE;
        long percent = Math.round(TAX_RATE * 100);

        StringBuilder document = new StringBuilder()
                .append("ONLINE AND CHECK DONATIONS\n")
                .append("Tax added on top: ").append(percent).append("% of each donation\n");
        if (taxed.isEmpty()) {
            document.append("  None recorded.\n");
        } else {
            document.append(String.format(Locale.US, "  %-7s  %-11s  %-12s  %9s  %9s  %9s\n",
                    "No.", "Date", "Campaign", "Donated", "Tax", "Total"));
        }
        for (Donation donation : taxed) {
            double donationTax = donation.getAmount() * TAX_RATE;
            document.append(String.format(Locale.US, "  #%06d  %s  %-12s  %9.2f  %9.2f  %9.2f\n",
                    donation.getId(), donation.getDate().format(DAY), fit(donation.getCampaign().getTitle(), 12),
                    donation.getAmount(), donationTax, donation.getAmount() + donationTax));
        }
        document.append(String.format(Locale.US, "%-17s: EGP %.2f\n", "Total donated", donated))
                .append(String.format(Locale.US, "%-17s: EGP %.2f\n", "Tax added (" + percent + "%)", tax))
                .append(String.format(Locale.US, "%-17s: EGP %.2f\n", "Total with tax", donated + tax))
                .append(THIN)
                .append("IN-KIND DONATIONS (not valued, no tax added)\n");
        if (inKind.isEmpty()) {
            document.append("  None recorded.\n");
        }
        for (Donation donation : inKind) {
            document.append(String.format(Locale.US, "  #%06d  %s  %-20s  %s\n",
                    donation.getId(), donation.getDate().format(DAY), fit(donation.getCampaign().getTitle(), 20),
                    details(donation)));
        }
        return document.toString();
    }

    @Override
    protected String footer(Map<String, Object> data) {
        return THIN
                + "This statement lists the donations recorded in the\n"
                + "system for the year above. Keep it with your receipts\n"
                + "for your tax records.\n"
                + THICK;
    }

    private static String fit(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max - 1) + "…";
    }

    private static String details(Donation donation) {
        if (donation instanceof OnlineDonation online) {
            return "Transaction " + online.getTransactionId();
        }
        if (donation instanceof CheckDonation check) {
            return "Check " + check.getCheckNumber() + " (" + check.getBankName() + ")";
        }
        if (donation instanceof InKindDonation inKind) {
            return inKind.getQuantity() + " x " + inKind.getItemName();
        }
        return "";
    }

    private static List<Donation> donations(Map<String, Object> data) {
        return ((List<?>) data.get("donations")).stream()
                .map(Donation.class::cast)
                .toList();
    }
}
