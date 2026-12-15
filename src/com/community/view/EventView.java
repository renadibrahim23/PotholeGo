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
        double ticketPrice,
        EventStatus status) {

    public static EventView from(Event event) {
        return new EventView(
                event.getId(),
                event.getTitle(),
                event.getDescription(),
                event.getType(),
                event.getStartsAt(),
                event.getEndsAt(),
                event.getLocation(),
                event.getTicketPrice(),
                event.getStatus());
    }
}
