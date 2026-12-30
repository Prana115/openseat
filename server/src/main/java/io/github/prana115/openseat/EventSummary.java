package io.github.prana115.openseat;

import java.time.Instant;
import java.util.UUID;

/** An event plus live seat counts. Safe to show to anybody: it has no personal data. */
public record EventSummary(
        UUID id, String title, String description, String location,
        Instant startsAt, int capacity, int offerMinutes,
        int confirmed, int offered, int waitlisted, int checkedIn) {}
