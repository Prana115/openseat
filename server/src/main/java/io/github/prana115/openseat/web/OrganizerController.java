package io.github.prana115.openseat.web;

import io.github.prana115.openseat.Activity;
import io.github.prana115.openseat.EventRepository;
import io.github.prana115.openseat.EventSummary;
import io.github.prana115.openseat.Problems.NotFound;
import io.github.prana115.openseat.Registration;
import io.github.prana115.openseat.RegistrationRepository;
import io.github.prana115.openseat.SeatService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Everything here needs an organizer session; see SecurityConfig. */
@RestController
@RequestMapping("/api/organizer")
class OrganizerController {

    record NewEvent(
            @NotBlank @Size(max = 120) String title,
            @NotNull @Size(max = 2000) String description,
            @NotBlank @Size(max = 120) String location,
            @NotNull Instant startsAt,
            @Min(1) @Max(5000) int capacity,
            @Min(1) @Max(10080) int offerMinutes) {}

    record CapacityChange(@Min(1) @Max(5000) int capacity) {}

    record ControlRoom(EventSummary event, List<Registration> roster, List<Activity> activity) {}

    private final SeatService seats;
    private final EventRepository events;
    private final RegistrationRepository registrations;

    OrganizerController(SeatService seats, EventRepository events, RegistrationRepository registrations) {
        this.seats = seats;
        this.events = events;
        this.registrations = registrations;
    }

    @GetMapping("/events")
    List<EventSummary> all() {
        return events.all();
    }

    @PostMapping("/events")
    @ResponseStatus(HttpStatus.CREATED)
    EventSummary create(@Valid @RequestBody NewEvent e) {
        return summary(seats.createEvent(
                e.title().strip(), e.description().strip(), e.location().strip(),
                e.startsAt(), e.capacity(), e.offerMinutes()));
    }

    @GetMapping("/events/{id}")
    ControlRoom controlRoom(@PathVariable UUID id) {
        return new ControlRoom(summary(id), registrations.roster(id), registrations.recentActivity(id, 50));
    }

    @PatchMapping("/events/{id}/capacity")
    EventSummary changeCapacity(@PathVariable UUID id, @Valid @RequestBody CapacityChange change) {
        seats.changeCapacity(id, change.capacity());
        return summary(id);
    }

    @PostMapping("/registrations/{id}/check-in")
    Registration checkIn(@PathVariable UUID id) {
        return seats.checkIn(id);
    }

    @GetMapping(path = "/events/{id}/roster.csv", produces = "text/csv")
    ResponseEntity<String> csv(@PathVariable UUID id) {
        summary(id);
        var csv = new StringBuilder("name,email,status,registered_at,checked_in_at\n");
        for (var r : registrations.roster(id)) {
            csv.append(Csv.row(r.name(), r.email(), r.status(), r.createdAt(), r.checkedInAt()));
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"roster.csv\"")
                .body(csv.toString());
    }

    private EventSummary summary(UUID id) {
        return events.summary(id).orElseThrow(() -> new NotFound("That event does not exist."));
    }
}
