package io.github.prana115.openseat.web;

import io.github.prana115.openseat.EventRepository;
import io.github.prana115.openseat.EventSummary;
import io.github.prana115.openseat.Problems.Conflict;
import io.github.prana115.openseat.Problems.NotFound;
import io.github.prana115.openseat.Registration;
import io.github.prana115.openseat.RegistrationRepository;
import io.github.prana115.openseat.SeatService;
import io.github.prana115.openseat.Status;
import io.github.prana115.openseat.TicketTokens;
import io.github.prana115.openseat.config.OpenSeatProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** What an attendee can do. No login: a registration is managed through its signed token. */
@RestController
@RequestMapping("/api")
class PublicController {

    record RegisterRequest(
            @NotBlank(message = "Enter your name") @Size(max = 100) String name,
            @NotBlank(message = "Enter your email") @Email(message = "Enter a valid email") @Size(max = 254) String email) {}

    /** placeInLine is only set while waiting. */
    record Ticket(String token, String name, Status status, Integer placeInLine,
                  Instant offerExpiresAt, boolean checkedIn, EventSummary event) {}

    private final SeatService seats;
    private final EventRepository events;
    private final RegistrationRepository registrations;
    private final TicketTokens tokens;
    private final LiveUpdates live;
    private final OpenSeatProperties props;
    private final Clock clock;

    PublicController(SeatService seats, EventRepository events, RegistrationRepository registrations,
                     TicketTokens tokens, LiveUpdates live, OpenSeatProperties props, Clock clock) {
        this.seats = seats;
        this.events = events;
        this.registrations = registrations;
        this.tokens = tokens;
        this.live = live;
        this.props = props;
        this.clock = clock;
    }

    @GetMapping("/events")
    List<EventSummary> upcoming() {
        return events.upcoming(clock.instant());
    }

    @GetMapping("/events/{id}")
    EventSummary event(@PathVariable UUID id) {
        return events.summary(id).orElseThrow(() -> new NotFound("That event does not exist."));
    }

    @GetMapping(path = "/events/{id}/live", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    SseEmitter live(@PathVariable UUID id) {
        event(id); // 404 for unknown events, so strangers cannot fill the map with made-up ids
        return live.subscribe(id);
    }

    @PostMapping("/events/{id}/registrations")
    @ResponseStatus(HttpStatus.CREATED)
    Ticket register(@PathVariable UUID id, @Valid @RequestBody RegisterRequest request) {
        return ticket(seats.register(id, request.name(), request.email()));
    }

    @GetMapping("/registrations/{token}")
    Ticket view(@PathVariable String token) {
        return ticket(find(token));
    }

    @PostMapping("/registrations/{token}/accept")
    Ticket accept(@PathVariable String token) {
        return ticket(seats.accept(tokens.verify(token)));
    }

    @PostMapping("/registrations/{token}/cancel")
    Ticket cancel(@PathVariable String token) {
        return ticket(seats.cancel(tokens.verify(token)));
    }

    /** A calendar file for a confirmed seat. The entry links to the event and not to the ticket,
     *  because calendars get shared and whoever has the ticket link controls the ticket. */
    @GetMapping("/registrations/{token}/calendar.ics")
    ResponseEntity<String> calendar(@PathVariable String token) {
        var registration = find(token);
        if (registration.status() != Status.CONFIRMED) {
            throw new Conflict("Only a confirmed seat can be added to a calendar.");
        }
        var event = event(registration.eventId());
        var url = props.publicUrl() + "/events/" + event.id();
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "calendar", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"event.ics\"")
                .body(Ics.event(registration.id(), event, url, clock.instant()));
    }

    private Registration find(String token) {
        return registrations.find(tokens.verify(token))
                .orElseThrow(() -> new NotFound("That registration does not exist."));
    }

    private Ticket ticket(Registration r) {
        var place = r.status() == Status.WAITLISTED ? registrations.placeInLine(r) : null;
        return new Ticket(tokens.issue(r.id()), r.name(), r.status(), place,
                r.offerExpiresAt(), r.checkedInAt() != null, event(r.eventId()));
    }
}
