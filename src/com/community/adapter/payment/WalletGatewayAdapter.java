package com.community.adapter.payment;

import com.community.adapter.payment.vendor.WalletProviderClient;
import com.community.model.user.User;
import com.community.strategy.payment.PaymentResult;
import com.community.strategy.payment.RefundResult;

// Adapter: translates PaymentGateway calls into the wallet provider's debit/reverse calls
// and its numeric reply codes into success flags and messages.
public class WalletGatewayAdapter implements PaymentGateway {
    static final String PREFIX = "WLT-";

    private final WalletProviderClient client;

    public WalletGatewayAdapter(WalletProviderClient client) {
        this.client = client;
    }

    @Override
    public PaymentResult charge(User payer, double amount) {
        WalletProviderClient.Reply reply = client.debitWallet(payer.getEmail(), amount, "PG-" + payer.getId());
        if (reply.code() != 0) {
            return new PaymentResult(false, null, "Wallet payment failed: " + reply.text());
        }
        return new PaymentResult(true, PREFIX + reply.receiptNo(), "Mobile wallet payment approved");
    }

    @Override
    public RefundResult refund(String transactionId, double amount) {
        WalletProviderClient.Reply reply = client.reverseDebit(strip(transactionId), amount);
        if (reply.code() != 0) {
            return new RefundResult(false, null, "Wallet reversal failed: " + reply.text());
        }
        return new RefundResult(true, "RF-" + PREFIX + reply.receiptNo(), "Wallet payment reversed");
    }

    private static String strip(String transactionId) {
        return transactionId != null && transactionId.startsWith(PREFIX)
                ? transactionId.substring(PREFIX.length()) : transactionId;
    }
}
