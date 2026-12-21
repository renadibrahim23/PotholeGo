package com.community.view;

import java.time.LocalDateTime;

import com.community.model.event.Event;
import com.community.model.event.EventStatus;
import com.community.model.event.EventType;

public record EventView(
        int id,
        String title,
        String description,
        EventType type,
        LocalDateTime startsAt,
        LocalDateTime endsAt,
        String location,
        Integer districtId,
        Integer createdBy,
        double ticketPrice,
        EventStatus status,
        boolean registered,
        boolean attended) {

    public static EventView from(Event event) {
        return from(event, false, false);
    }

    public static EventView from(Event event, boolean registered, boolean attended) {
        return new EventView(
                event.getId(),
                event.getTitle(),
                event.getDescription(),
                event.getType(),
                event.getStartsAt(),
                event.getEndsAt(),
                event.getLocation(),
                event.getDistrictId(),
                event.getCreatedBy(),
                event.getTicketPrice(),
                event.getStatus(),
                registered,
                attended);
    }
}
