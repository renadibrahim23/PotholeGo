package com.community.adapter.payment.vendor;

import java.math.BigDecimal;
import java.util.UUID;

// Adaptee: simulates a bank's transfer API. Uses BigDecimal and returns a ticket with a
// settled flag; money going back is a "return of funds", not a refund.
public class BankTransferClient {
    public record Ticket(String reference, boolean settled, String note) {
    }

    public Ticket submitTransfer(String accountHolder, BigDecimal amount, String narrative) {
        if (amount == null || amount.signum() <= 0) {
            return new Ticket(null, false, "Amount must be positive");
        }
        return new Ticket(UUID.randomUUID().toString().substring(0, 8).toUpperCase(), true, "Settled");
    }

    public Ticket returnFunds(String originalReference, BigDecimal amount) {
        if (originalReference == null || originalReference.isBlank() || amount == null || amount.signum() <= 0) {
            return new Ticket(null, false, "Original transfer not found");
        }
        return new Ticket(UUID.randomUUID().toString().substring(0, 8).toUpperCase(), true, "Returned");
    }
}
