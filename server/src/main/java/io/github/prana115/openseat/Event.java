package io.github.prana115.openseat;

import java.time.Instant;
import java.util.UUID;

public record Event(
        UUID id, String title, String description, String location,
        Instant startsAt, int capacity, int offerMinutes) {

    boolean hasStarted(Instant now) {
        return !now.isBefore(startsAt);
    }
}
