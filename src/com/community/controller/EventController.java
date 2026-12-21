package com.community.controller;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.community.template.AttendanceCertificateGenerator;
import com.community.model.event.Event;
import com.community.model.event.EventRegistration;
import com.community.model.event.EventStatus;
import com.community.model.event.EventType;
import com.community.model.lookup.District;
import com.community.model.lookup.Role;
import com.community.model.user.User;
import com.community.repository.DistrictRepository;
import com.community.repository.EventRegistrationRepository;
import com.community.repository.EventRepository;
import com.community.repository.UserRepository;
import com.community.facade.PaymentFacade;
import com.community.strategy.notification.NotificationSender;
import com.community.strategy.payment.PaymentResult;
import com.community.strategy.payment.PaymentStrategies;
import com.community.strategy.payment.PaymentStrategy;
import com.community.view.EventAttendeeView;
import com.community.view.EventTicketView;
import com.community.view.EventView;

import jakarta.servlet.http.HttpSession;

@RestController
@RequestMapping("/api")
public class EventController {
    private final EventRepository events;
    private final EventRegistrationRepository registrations;
    private final DistrictRepository districts;
    private final UserRepository users;
    private final NotificationSender notificationSender;
    private final PaymentFacade payments;

    public EventController(
            EventRepository events, EventRegistrationRepository registrations, DistrictRepository districts,
            UserRepository users,
            NotificationSender notificationSender, PaymentFacade payments) {
        this.events = events;
        this.registrations = registrations;
        this.districts = districts;
        this.users = users;
        this.notificationSender = notificationSender;
        this.payments = payments;
    }

    public record EventRequest(
            String title,
            String description,
            EventType type,
            LocalDateTime startsAt,
            LocalDateTime endsAt,
            String location,
            Double ticketPrice,
            Integer districtId) {
    }

    public record StatusRequest(EventStatus status) {
    }

    public record RegistrationRequest(String paymentMethod) {
    }

    @GetMapping("/events")
    public List<EventView> publicEvents(HttpSession session) {
        Map<Integer, Boolean> attendanceByEvent = AuthController.findCurrentUser(session, users)
                .filter(user -> Role.RESIDENT.equalsIgnoreCase(user.getRole().getName()))
                .map(user -> registrations.findAttendanceByEventForUser(user.getId()))
                .orElseGet(Map::of);
        return events.findPublished().stream()
                .map(event -> {
                    Boolean attended = attendanceByEvent.get(event.getId());
                    return EventView.from(event, attended != null, Boolean.TRUE.equals(attended));
                })
                .toList();
    }

    @GetMapping("/events/{id}")
    public EventView publicEvent(@PathVariable int id) {
        Event event = events.findById(id)
                .filter(e -> e.getStatus() == EventStatus.PUBLISHED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        return EventView.from(event);
    }

    @PostMapping("/events/{id}/registrations")
    @ResponseStatus(HttpStatus.CREATED)
    public EventTicketView register(
            @PathVariable int id, @RequestBody(required = false) RegistrationRequest request, HttpSession session) {
        User resident = requireResident(session);
        Event event = events.findById(id)
                .filter(e -> e.getStatus() == EventStatus.PUBLISHED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        if (!event.getStartsAt().isAfter(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Registration is closed because the event has started");
        }
        if (registrations.findForEventAndUser(id, resident.getId()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You are already registered for this event");
        }

        String paymentMethod;
        String paymentReference = null;
        double amountPaid = event.getTicketPrice();
        if (amountPaid == 0) {
            paymentMethod = "FREE";
        } else {
            String requestedMethod = request == null ? null : request.paymentMethod();
            PaymentStrategy strategy = PaymentStrategies.find(requestedMethod)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.BAD_REQUEST, "Payment method must be Card, Wallet or Bank"));
            PaymentResult result = payments.charge(resident, requestedMethod, strategy, amountPaid,
                    PaymentFacade.EVENT_TICKET, "Ticket: " + event.getTitle());
            if (!result.success()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, result.message());
            }
            paymentMethod = requestedMethod.trim().toUpperCase(Locale.ROOT);
            paymentReference = result.transactionId();
        }

        EventRegistration registration = new EventRegistration();
        registration.setEventId(id);
        registration.setUserId(resident.getId());
        registration.setTicketCode(UUID.randomUUID().toString().replace("-", ""));
        registration.setPaymentMethod(paymentMethod);
        registration.setPaymentReference(paymentReference);
        registration.setAmountPaid(amountPaid);
        EventRegistration created = registrations.create(registration)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT, "You are already registered for this event"));
        notifyRegistration(resident, event);
        return EventTicketView.from(event, created, resident.getName());
    }

    @GetMapping("/events/{id}/ticket")
    public EventTicketView myTicket(@PathVariable int id, HttpSession session) {
        User resident = requireResident(session);
        Event event = events.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        EventRegistration registration = registrations.findForEventAndUser(id, resident.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ticket not found"));
        return EventTicketView.from(event, registration, resident.getName());
    }

    @GetMapping(value = "/events/{id}/certificate", produces = MediaType.TEXT_PLAIN_VALUE)
    public String attendanceCertificate(@PathVariable int id, HttpSession session) {
        User resident = requireResident(session);
        Event event = events.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        EventRegistration registration = registrations.findForEventAndUser(id, resident.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration not found"));
        if (registration.getCheckedInAt() == null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Attendance must be marked before a certificate can be issued");
        }
        return new AttendanceCertificateGenerator().generate(Map.of(
                "event", event,
                "registration", registration,
                "attendeeName", resident.getName()));
    }

    @GetMapping("/admin/events")
    public List<EventView> adminEvents(HttpSession session) {
        AuthController.requireAdmin(session, users);
        return events.findAll().stream().map(EventView::from).toList();
    }

    @GetMapping("/admin/districts")
    public List<District> adminDistricts(HttpSession session) {
        AuthController.requireAdmin(session, users);
        return districts.findAll();
    }

    @GetMapping("/admin/events/{id}/attendees")
    public List<EventAttendeeView> attendees(@PathVariable int id, HttpSession session) {
        AuthController.requireAdmin(session, users);
        findEvent(id);
        return registrations.findAttendees(id).stream().map(EventAttendeeView::from).toList();
    }

    @PostMapping("/admin/events/{id}/attendees/{registrationId}/attend")
    public EventAttendeeView markAttended(
            @PathVariable int id, @PathVariable int registrationId, HttpSession session) {
        User admin = AuthController.requireAdmin(session, users);
        Event event = findEvent(id);
        if (event.getStatus() != EventStatus.PUBLISHED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only published events can mark attendance");
        }
        if (event.getStartsAt().isAfter(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Attendance cannot be marked before the event starts");
        }
        EventRegistration registration = registrations.findForEventAndRegistrationId(id, registrationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Attendee not found for this event"));
        if (registration.getCheckedInAt() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This attendee has already been marked as attended");
        }
        if (!registrations.markAttended(id, registrationId, admin.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This attendee has already been marked as attended");
        }
        EventRegistration checkedIn = registrations.findForEventAndRegistrationId(id, registrationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Attendee not found"));
        return EventAttendeeView.from(checkedIn);
    }

    @PostMapping("/admin/events")
    @ResponseStatus(HttpStatus.CREATED)
    public EventView create(@RequestBody EventRequest request, HttpSession session) {
        User admin = AuthController.requireAdmin(session, users);
        validate(request);
        if (request.endsAt().toLocalDate().isBefore(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Event end date cannot be before today");
        }
        validateDistrict(request.districtId());
        Event event = fromRequest(request);
        event.setStatus(EventStatus.DRAFT);
        event.setCreatedBy(admin.getId());
        return EventView.from(events.create(event));
    }

    @PutMapping("/admin/events/{id}")
    public EventView update(@PathVariable int id, @RequestBody EventRequest request, HttpSession session) {
        AuthController.requireAdmin(session, users);
        validate(request);
        validateDistrict(request.districtId());
        Event event = findEvent(id);
        if (event.getStatus() == EventStatus.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cancelled events cannot be edited");
        }
        Event updated = fromRequest(request);
        updated.setId(id);
        updated.setStatus(event.getStatus());
        updated.setCreatedBy(event.getCreatedBy());
        if (!events.update(updated)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Event " + id + " not found");
        }
        return EventView.from(updated);
    }

    @PutMapping("/admin/events/{id}/status")
    public EventView updateStatus(
            @PathVariable int id, @RequestBody StatusRequest request, HttpSession session) {
        AuthController.requireAdmin(session, users);
        if (request.status() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Event status is required");
        }
        Event event = findEvent(id);
        if (!canTransition(event.getStatus(), request.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Event status cannot change from " + event.getStatus() + " to " + request.status());
        }
        if (event.getStatus() != request.status() && !events.updateStatus(id, request.status())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Event " + id + " not found");
        }
        event.setStatus(request.status());
        return EventView.from(event);
    }

    private Event findEvent(int id) {
        return events.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event " + id + " not found"));
    }

    private void notifyRegistration(User resident, Event event) {
        try {
            notificationSender.send(
                    resident,
                    "Your registration for \"" + event.getTitle() + "\" is confirmed. "
                            + "The event starts at " + event.getStartsAt() + " at " + event.getLocation() + ".");
        } catch (RuntimeException e) {
            System.err.println("Event registration notification failed: " + e.getMessage());
        }
    }

    private static Event fromRequest(EventRequest request) {
        return new Event(
                0,
                request.title().trim(),
                request.description().trim(),
                request.type(),
                request.startsAt(),
                request.endsAt(),
                request.location().trim(),
                request.ticketPrice(),
                null);
    }

    private void validateDistrict(Integer districtId) {
        if (districtId != null && !districts.existsById(districtId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected district does not exist");
        }
    }

    private static void validate(EventRequest request) {
        if (request == null
                || request.title() == null || request.title().isBlank()
                || request.description() == null || request.description().isBlank()
                || request.type() == null
                || request.startsAt() == null || request.endsAt() == null
                || request.location() == null || request.location().isBlank()
                || request.ticketPrice() == null || !Double.isFinite(request.ticketPrice())
                || request.ticketPrice() < 0
                || request.districtId() != null && request.districtId() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Title, description, type, start and end times, location, and a non-negative ticket price are required");
        }
        if (!request.endsAt().isAfter(request.startsAt())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Event end time must be after its start time");
        }
    }

    private static boolean canTransition(EventStatus current, EventStatus next) {
        if (current == next) {
            return true;
        }
        return current == EventStatus.DRAFT
                && (next == EventStatus.PUBLISHED || next == EventStatus.CANCELLED)
                || current == EventStatus.PUBLISHED && next == EventStatus.CANCELLED;
    }

    private User requireResident(HttpSession session) {
        User user = AuthController.requireUser(session, users);
        if (!Role.RESIDENT.equalsIgnoreCase(user.getRole().getName())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Resident registration is required");
        }
        return user;
    }
}
