package com.community.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.community.model.payment.PaymentRecord;
import com.community.model.user.User;
import com.community.repository.UserRepository;
import com.community.service.PaymentService;

import jakarta.servlet.http.HttpSession;

// Payments and refunds for the admin panel.
@RestController
@RequestMapping("/api/admin/payments")
public class PaymentController {
    private final PaymentService payments;
    private final UserRepository users;

    public PaymentController(PaymentService payments, UserRepository users) {
        this.payments = payments;
        this.users = users;
    }

    public record RefundRequest(String reason) {
    }

    public record PaymentsOverview(
            double totalCollected,
            double totalRefunded,
            long successCount,
            long refundCount,
            long failedCount,
            List<PaymentRecord> payments) {
    }

    @GetMapping
    public PaymentsOverview list(HttpSession session) {
        AuthController.requireAdmin(session, users);
        List<PaymentRecord> all = payments.findAll();
        return new PaymentsOverview(
                all.stream().filter(p -> "SUCCESS".equals(p.status())).mapToDouble(PaymentRecord::amount).sum(),
                all.stream().filter(p -> "REFUNDED".equals(p.status())).mapToDouble(PaymentRecord::amount).sum(),
                all.stream().filter(p -> "SUCCESS".equals(p.status())).count(),
                all.stream().filter(p -> "REFUNDED".equals(p.status())).count(),
                all.stream().filter(p -> "FAILED".equals(p.status())).count(),
                all);
    }

    @PostMapping("/{id}/refund")
    public PaymentRecord refund(@PathVariable int id, @RequestBody(required = false) RefundRequest req,
                                HttpSession session) {
        User admin = AuthController.requireAdmin(session, users);
        return payments.refund(id, req == null ? null : req.reason(), admin);
    }
}
