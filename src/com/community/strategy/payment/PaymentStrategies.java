package com.community.strategy.payment;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class PaymentStrategies {
    private static final Map<String, PaymentStrategy> METHODS = Map.of(
            "card", new CardPaymentStrategy(),
            "wallet", new WalletPaymentStrategy(),
            "bank", new BankTransferPaymentStrategy());

    private PaymentStrategies() {
    }

    public static Optional<PaymentStrategy> find(String method) {
        return method == null
                ? Optional.empty()
                : Optional.ofNullable(METHODS.get(method.trim().toLowerCase(Locale.ROOT)));
    }
}
