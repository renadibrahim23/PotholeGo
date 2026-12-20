package com.community.strategy.payment;

import com.community.adapter.payment.CardGatewayAdapter;
import com.community.adapter.payment.PaymentGateway;
import com.community.adapter.payment.vendor.CardProcessorClient;
import com.community.model.user.User;

// simulated: the real work is done by a gateway adapter around a (fake) provider SDK
public class CardPaymentStrategy implements PaymentStrategy {
    private final PaymentGateway gateway;

    public CardPaymentStrategy() {
        this(new CardGatewayAdapter(new CardProcessorClient()));
    }

    public CardPaymentStrategy(PaymentGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public PaymentResult pay(User payer, double amount) {
        return gateway.charge(payer, amount);
    }

    @Override
    public RefundResult refund(String transactionId, double amount) {
        return gateway.refund(transactionId, amount);
    }
}
