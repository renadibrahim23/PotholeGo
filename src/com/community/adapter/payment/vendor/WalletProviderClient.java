package com.community.adapter.payment.vendor;

import java.util.UUID;

// Adaptee: simulates a mobile-wallet provider. It answers with numeric codes
// (0 = ok) and talks about "debits" and "reversals" instead of charges and refunds.
public class WalletProviderClient {
    public record Reply(int code, String receiptNo, String text) {
    }

    public Reply debitWallet(String walletHolder, double amountEgp, String merchantRef) {
        if (amountEgp <= 0) {
            return new Reply(41, null, "Invalid amount");
        }
        return new Reply(0, UUID.randomUUID().toString().substring(0, 8).toUpperCase(), "OK");
    }

    public Reply reverseDebit(String receiptNo, double amountEgp) {
        if (receiptNo == null || receiptNo.isBlank() || amountEgp <= 0) {
            return new Reply(44, null, "Unknown receipt");
        }
        return new Reply(0, UUID.randomUUID().toString().substring(0, 8).toUpperCase(), "REVERSED");
    }
}
