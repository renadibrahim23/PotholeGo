package com.community.adapter.payment;

import java.math.BigDecimal;
import java.math.RoundingMode;

import com.community.adapter.payment.vendor.BankTransferClient;
import com.community.model.user.User;
import com.community.strategy.payment.PaymentResult;
import com.community.strategy.payment.RefundResult;

// Adapter: translates PaymentGateway calls into the bank's transfer / return-of-funds calls.
public class BankTransferGatewayAdapter implements PaymentGateway {
    static final String PREFIX = "BNK-";

    private final BankTransferClient client;

    public BankTransferGatewayAdapter(BankTransferClient client) {
        this.client = client;
    }

    @Override
    public PaymentResult charge(User payer, double amount) {
        BankTransferClient.Ticket ticket = client.submitTransfer(payer.getName(), money(amount), "Pothole Go payment");
        if (!ticket.settled()) {
            return new PaymentResult(false, null, "Bank transfer failed: " + ticket.note());
        }
        return new PaymentResult(true, PREFIX + ticket.reference(), "Bank transfer received");
    }

    @Override
    public RefundResult refund(String transactionId, double amount) {
        BankTransferClient.Ticket ticket = client.returnFunds(strip(transactionId), money(amount));
        if (!ticket.settled()) {
            return new RefundResult(false, null, "Bank return failed: " + ticket.note());
        }
        return new RefundResult(true, "RF-" + PREFIX + ticket.reference(), "Bank transfer returned");
    }

    private static BigDecimal money(double amount) {
        return BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP);
    }

    private static String strip(String transactionId) {
        return transactionId != null && transactionId.startsWith(PREFIX)
                ? transactionId.substring(PREFIX.length()) : transactionId;
    }
}
