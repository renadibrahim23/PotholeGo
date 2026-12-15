package com.community.view;

import java.time.LocalDateTime;
import java.util.Map;

import com.community.template.TicketDocumentGenerator;
import com.community.model.event.Event;
import com.community.model.event.EventRegistration;
import com.community.model.event.EventStatus;

public record EventTicketView(
        int registrationId,
        int eventId,
        String eventTitle,
        EventStatus eventStatus,
        LocalDateTime startsAt,
        String location,
        double amountPaid,
        String paymentMethod,
        String paymentReference,
        LocalDateTime registeredAt,
        LocalDateTime checkedInAt,
        String document) {

    public static EventTicketView from(Event event, EventRegistration registration, String attendeeName) {
        String document = new TicketDocumentGenerator().generate(Map.of(
                "event", event,
                "registration", registration,
                "attendeeName", attendeeName));
        return new EventTicketView(
                registration.getId(),
                event.getId(),
                event.getTitle(),
                event.getStatus(),
                event.getStartsAt(),
                event.getLocation(),
                registration.getAmountPaid(),
                registration.getPaymentMethod(),
                registration.getPaymentReference(),
                registration.getRegisteredAt(),
                registration.getCheckedInAt(),
                document);
    }
}
