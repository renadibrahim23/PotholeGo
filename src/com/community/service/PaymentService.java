package com.community.service;

import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.community.model.payment.PaymentRecord;
import com.community.model.user.User;
import com.community.repository.DonationRepository;
import com.community.repository.EventRegistrationRepository;
import com.community.repository.PaymentRepository;
import com.community.repository.UserRepository;
import com.community.strategy.notification.NotificationSender;
import com.community.strategy.payment.PaymentProcessor;
import com.community.strategy.payment.PaymentResult;
import com.community.strategy.payment.PaymentStrategies;
import com.community.strategy.payment.PaymentStrategy;
import com.community.strategy.payment.RefundResult;

// Runs payments and refunds through the Strategy (which uses the gateway adapters)
// and keeps the ledger the admin Payments page reads.
@Service
public class PaymentService {
    public static final String DONATION = "DONATION";
    public static final String EVENT_TICKET = "EVENT_TICKET";

    private final PaymentRepository ledger;
    private final DonationRepository donations;
    private final EventRegistrationRepository registrations;
    private final UserRepository users;
    private final NotificationSender notifications;

    public PaymentService(PaymentRepository ledger, DonationRepository donations,
                          EventRegistrationRepository registrations, UserRepository users, NotificationSender notifications) {
        this.ledger = ledger;
        this.donations = donations;
        this.registrations = registrations;
        this.users = users;
        this.notifications = notifications;
    }

    // Charges through the given strategy and records the outcome (successful or not).
    public PaymentResult charge(User payer, String method, PaymentStrategy strategy, double amount,
                                String purpose, String description) {
        PaymentResult result = new PaymentProcessor(strategy).process(payer, amount);
        if (amount > 0) { // a non-positive amount is a bad request, not a payment attempt
            try {
                ledger.record(payer.getId(), method.trim().toUpperCase(Locale.ROOT), amount,
                        result.success() ? "SUCCESS" : "FAILED", result.transactionId(), purpose, description);
            } catch (RuntimeException e) {
                // the money already moved; a ledger problem must not undo the donation or ticket
                System.err.println("Could not record payment " + result.transactionId() + ": " + e.getMessage());
            }
        }
        return result;
    }

    // Full refund of one successful payment, then undoes what it paid for.
    public PaymentRecord refund(int paymentId, String reason, User admin) {
        PaymentRecord payment = ledger.findById(paymentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found"));
        if (!"SUCCESS".equals(payment.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "REFUNDED".equals(payment.status()) ? "This payment was already refunded"
                            : "Only successful payments can be refunded");
        }
        if (EVENT_TICKET.equals(payment.purpose()) && registrations.isCheckedInByPaymentReference(payment.reference())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The attendee was already checked in, so this ticket cannot be refunded");
        }
        PaymentStrategy strategy = PaymentStrategies.find(payment.method().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Unknown payment method " + payment.method()));

        RefundResult result = new PaymentProcessor(strategy).refund(payment.reference(), payment.amount());
        if (!result.success()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, result.message());
        }
        String cleanReason = reason == null || reason.isBlank() ? null : reason.trim();
        if (!ledger.markRefunded(paymentId, result.refundId(), payment.amount(), cleanReason, admin.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This payment was already refunded");
        }

        // undo the donation / ticket this payment bought
        try {
            if (DONATION.equals(payment.purpose())) {
                donations.markRefunded(payment.reference());
            } else if (EVENT_TICKET.equals(payment.purpose())) {
                registrations.deleteByPaymentReference(payment.reference());
            }
        } catch (RuntimeException e) {
            System.err.println("Refunded " + payment.reference() + " but could not update its record: " + e.getMessage());
        }

        users.findById(payment.payerId()).ifPresent(payer -> notifications.send(payer, String.format(
                "Your %s payment of %,.2f EGP (%s) was refunded.", payment.method().toLowerCase(Locale.ROOT),
                payment.amount(), payment.reference())));
        return ledger.findById(paymentId).orElse(payment);
    }

    public java.util.List<PaymentRecord> findAll() {
        return ledger.findAll();
    }
}
