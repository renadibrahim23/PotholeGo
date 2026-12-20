package com.community.strategy.notification;

// outcome of one delivery attempt: providerRef is the provider's own message id (null on failure)
public record DeliveryResult(boolean success, String providerRef, String detail) {
}
