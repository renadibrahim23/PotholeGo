package com.community.strategy.payment;

public record RefundResult(boolean success, String refundId, String message) {
}
