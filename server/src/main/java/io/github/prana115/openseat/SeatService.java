package io.github.prana115.openseat;

import io.github.prana115.openseat.Problems.Conflict;
import io.github.prana115.openseat.Problems.NotFound;
import io.github.prana115.openseat.notify.Outbox;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The rules for who gets a seat.
 *
 * <p>Two things must always be true, however many requests arrive at once:
 * <ol>
 *   <li>confirmed + offered seats never exceed capacity;
 *   <li>nobody is offered a seat before somebody who has waited longer.
 * </ol>
 * Every method that changes a seat locks the event row first. That one lock is what makes the
 * "count the seats, then act on the count" steps below safe.
 */
@Service
public class SeatService {

    /** Published on every change, so open dashboards know to refresh. */
    public record EventChanged(UUID eventId) {}

    private final EventRepository events;
    private final RegistrationRepository registrations;
    private final Outbox outbox;
    private final ApplicationEventPublisher publisher;
    private final Clock clock;

    SeatService(EventRepository events, RegistrationRepository registrations, Outbox outbox,
                ApplicationEventPublisher publisher, Clock clock) {
        this.events = events;
        this.registrations = registrations;
        this.outbox = outbox;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Transactional
    public UUID createEvent(String title, String description, String location,
                            Instant startsAt, int capacity, int offerMinutes) {
        var now = clock.instant();
        if (!startsAt.isAfter(now)) throw new Conflict("The event has to start in the future.");
        var event = new Event(UUID.randomUUID(), title, description, location, startsAt, capacity, offerMinutes);
        events.insert(event, now);
        return event.id();
    }

    @Transactional
    public Registration register(UUID eventId, String name, String email) {
        var now = clock.instant();
        var event = lock(eventId);
        if (event.hasStarted(now)) throw new Conflict("Registration has closed because the event has started.");

        // A free seat is not enough: if people are waiting, a newcomer joins the back of the line.
        boolean seatFree = registrations.seatsHeld(eventId) < event.capacity()
                && registrations.waiting(eventId) == 0;
        var status = seatFree ? Status.CONFIRMED : Status.WAITLISTED;

        var id = UUID.randomUUID();
        try {
            registrations.insert(id, eventId, name.strip(), email.strip(), status, now);
        } catch (DuplicateKeyException e) {
            throw new Conflict("That email is already registered. Use the link we sent to manage it.");
        }
        record(eventId, id, status.name(), null, now);
        return get(id);
    }

    /** Claims an offered seat. Safe to call twice, for example after a double click. */
    @Transactional
    public Registration accept(UUID registrationId) {
        var now = clock.instant();
        var event = lock(get(registrationId).eventId());
        var registration = get(registrationId); // read again: it may have changed while we waited for the lock

        if (registration.status() == Status.CONFIRMED) return registration;
        if (registration.status() != Status.OFFERED) throw new Conflict("There is no seat on offer to claim.");

        if (!registration.offerExpiresAt().isAfter(now)) {
            // The deadline counts even if the sweep has not run yet. Expire it here and return
            // normally, because throwing would roll the expiry back.
            expireOverdueOffers(event, now);
            return get(registrationId);
        }
        change(registration, Status.CONFIRMED, null, now);
        return get(registrationId);
    }

    /** Gives up a seat, an offer or a place in line. Safe to call twice. */
    @Transactional
    public Registration cancel(UUID registrationId) {
        var now = clock.instant();
        var event = lock(get(registrationId).eventId());
        var registration = get(registrationId);

        if (!registration.status().isLive()) return registration;
        if (registration.checkedInAt() != null) throw new Conflict("You are already checked in.");

        change(registration, Status.CANCELLED, null, now);
        offerFreeSeats(event, now);
        return get(registrationId);
    }

    @Transactional
    public void changeCapacity(UUID eventId, int capacity) {
        var event = lock(eventId);
        int held = registrations.seatsHeld(eventId);
        if (capacity < held) {
            throw new Conflict("%d seats are already taken or on offer, so capacity cannot go below that.".formatted(held));
        }
        events.updateCapacity(eventId, capacity);
        offerFreeSeats(lock(event.id()), clock.instant());
        publisher.publishEvent(new EventChanged(eventId));
    }

    @Transactional
    public Registration checkIn(UUID registrationId) {
        var now = clock.instant();
        lock(get(registrationId).eventId());
        var registration = get(registrationId);
        if (registration.checkedInAt() != null) return registration;
        if (registration.status() != Status.CONFIRMED) throw new Conflict("Only a confirmed attendee can check in.");
        registrations.checkIn(registrationId, now);
        registrations.log(registration.eventId(), registrationId, "CHECKED_IN", now);
        publisher.publishEvent(new EventChanged(registration.eventId()));
        return get(registrationId);
    }

    /**
     * Expires overdue offers for one event and passes the seats on.
     *
     * @return true if there was an event to work on, so the caller knows to ask again
     */
    @Transactional
    public boolean sweepOneEvent() {
        var now = clock.instant();
        var event = events.lockOneWithOverdueOffer(now);
        event.ifPresent(e -> expireOverdueOffers(e, now));
        return event.isPresent();
    }

    private void expireOverdueOffers(Event event, Instant now) {
        for (var overdue : registrations.overdueOffers(event.id(), now)) {
            change(overdue, Status.EXPIRED, null, now);
        }
        offerFreeSeats(event, now);
    }

    /** Offers every free seat to whoever has waited longest. The caller must hold the event lock. */
    private void offerFreeSeats(Event event, Instant now) {
        if (event.hasStarted(now)) return;
        int free = event.capacity() - registrations.seatsHeld(event.id());
        if (free <= 0) return;

        var deadline = now.plus(Duration.ofMinutes(event.offerMinutes()));
        if (deadline.isAfter(event.startsAt())) deadline = event.startsAt();
        for (var next : registrations.nextInLine(event.id(), free)) {
            change(next, Status.OFFERED, deadline, now);
        }
    }

    private void change(Registration r, Status to, Instant offerExpiresAt, Instant now) {
        registrations.setStatus(r.id(), to, offerExpiresAt);
        // "Claimed" and "confirmed straight away" read differently in the activity log.
        var kind = r.status() == Status.OFFERED && to == Status.CONFIRMED ? "CLAIMED" : to.name();
        record(r.eventId(), r.id(), kind, offerExpiresAt, now);
    }

    /** History, email and live update all follow from one status change and commit with it. */
    private void record(UUID eventId, UUID registrationId, String kind, Instant offerExpiresAt, Instant now) {
        registrations.log(eventId, registrationId, kind, now);
        outbox.add(registrationId, kind, offerExpiresAt, now);
        publisher.publishEvent(new EventChanged(eventId));
    }

    private Event lock(UUID eventId) {
        return events.lock(eventId).orElseThrow(() -> new NotFound("That event does not exist."));
    }

    private Registration get(UUID id) {
        return registrations.find(id).orElseThrow(() -> new NotFound("That registration does not exist."));
    }
}
