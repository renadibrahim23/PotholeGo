package com.community.view;

import java.time.LocalDateTime;

import com.community.model.event.EventRegistration;

public record EventAttendeeView(
        int registrationId,
        String residentName,
        String residentEmail,
        double amountPaid,
        String paymentMethod,
        String paymentReference,
        LocalDateTime registeredAt,
        LocalDateTime checkedInAt) {

    public static EventAttendeeView from(EventRegistration registration) {
        return new EventAttendeeView(
                registration.getId(),
                registration.getResidentName(),
                registration.getResidentEmail(),
                registration.getAmountPaid(),
                registration.getPaymentMethod(),
                registration.getPaymentReference(),
                registration.getRegisteredAt(),
                registration.getCheckedInAt());
    }
}
