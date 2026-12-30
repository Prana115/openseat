package io.github.prana115.openseat;

import java.time.Instant;
import java.util.UUID;

public record Registration(
        UUID id, UUID eventId, long queueNo, String name, String email, Status status,
        Instant offerExpiresAt, Instant checkedInAt, Instant createdAt) {}
