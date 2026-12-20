package com.community.adapter.payment.vendor;

import java.util.UUID;

// Adaptee: simulates a card processor's SDK. Amounts are in minor units (piastres)
// and results are status strings, nothing like our PaymentGateway.
public class CardProcessorClient {
    public record Charge(String id, String status, long amountMinor, String failureReason) {
    }

    public record Refund(String id, String status, String chargeId) {
    }

    public Charge createCharge(String customerEmail, long amountMinor, String currency) {
        if (amountMinor <= 0) {
            return new Charge(null, "failed", amountMinor, "invalid_amount");
        }
        String id = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        return new Charge(id, "succeeded", amountMinor, null);
    }

    public Refund createRefund(String chargeId, long amountMinor) {
        if (chargeId == null || chargeId.isBlank() || amountMinor <= 0) {
            return new Refund(null, "failed", chargeId);
        }
        return new Refund(UUID.randomUUID().toString().substring(0, 8).toUpperCase(), "succeeded", chargeId);
    }
}
