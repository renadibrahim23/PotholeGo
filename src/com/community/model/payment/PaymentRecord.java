package com.community.model.payment;

import java.time.OffsetDateTime;

// One row of the payment ledger, with its refund (if any) already joined in.
// status: SUCCESS, FAILED or REFUNDED. purpose: DONATION or EVENT_TICKET.
public record PaymentRecord(
        int id,
        String reference,
        String method,
        double amount,
        String status,
        String purpose,
        String description,
        int payerId,
        String payerName,
        String payerEmail,
        OffsetDateTime createdAt,
        String refundReference,
        String refundReason,
        String refundedBy,
        OffsetDateTime refundedAt) {
}
