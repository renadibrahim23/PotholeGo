package com.community.adapter.payment;

import com.community.model.user.User;
import com.community.strategy.payment.PaymentResult;
import com.community.strategy.payment.RefundResult;

// Adapter pattern, target interface: the one shape our payment strategies talk to.
// Every third-party provider has its own SDK, so each gets an adapter that implements this.
public interface PaymentGateway {
    PaymentResult charge(User payer, double amount);

    RefundResult refund(String transactionId, double amount);
}
