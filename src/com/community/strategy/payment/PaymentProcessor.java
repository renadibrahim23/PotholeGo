package com.community.strategy.payment;

import com.community.model.user.User;

// Strategy context: picks no method itself, it just runs the one it was given.
public class PaymentProcessor {
    private PaymentStrategy strategy;

    public PaymentProcessor(PaymentStrategy strategy) {
        this.strategy = strategy;
    }

    public void setStrategy(PaymentStrategy s) {
        this.strategy = s;
    }

    public PaymentResult process(User payer, double amount) {
        if (amount <= 0) {
            return new PaymentResult(false, null, "Amount must be greater than zero");
        }
        return strategy.pay(payer, amount);
    }

    public RefundResult refund(String transactionId, double amount) {
        if (transactionId == null || transactionId.isBlank()) {
            return new RefundResult(false, null, "Nothing to refund: no transaction reference");
        }
        if (amount <= 0) {
            return new RefundResult(false, null, "Refund amount must be greater than zero");
        }
        return strategy.refund(transactionId, amount);
    }
}
