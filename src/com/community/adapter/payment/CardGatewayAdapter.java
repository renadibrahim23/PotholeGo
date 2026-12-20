package com.community.adapter.payment;

import com.community.adapter.payment.vendor.CardProcessorClient;
import com.community.model.user.User;
import com.community.strategy.payment.PaymentResult;
import com.community.strategy.payment.RefundResult;

// Adapter: translates PaymentGateway calls into the card processor's SDK calls.
public class CardGatewayAdapter implements PaymentGateway {
    static final String PREFIX = "CARD-";
    private static final String CURRENCY = "EGP";

    private final CardProcessorClient client;

    public CardGatewayAdapter(CardProcessorClient client) {
        this.client = client;
    }

    @Override
    public PaymentResult charge(User payer, double amount) {
        CardProcessorClient.Charge charge = client.createCharge(payer.getEmail(), toMinor(amount), CURRENCY);
        if (!"succeeded".equals(charge.status())) {
            return new PaymentResult(false, null, "Card payment declined: " + charge.failureReason());
        }
        return new PaymentResult(true, PREFIX + charge.id(), "Card payment approved");
    }

    @Override
    public RefundResult refund(String transactionId, double amount) {
        CardProcessorClient.Refund refund = client.createRefund(strip(transactionId), toMinor(amount));
        if (!"succeeded".equals(refund.status())) {
            return new RefundResult(false, null, "Card refund was rejected");
        }
        return new RefundResult(true, "RF-" + PREFIX + refund.id(), "Card refunded");
    }

    private static long toMinor(double amount) {
        return Math.round(amount * 100);
    }

    private static String strip(String transactionId) {
        return transactionId != null && transactionId.startsWith(PREFIX)
                ? transactionId.substring(PREFIX.length()) : transactionId;
    }
}
