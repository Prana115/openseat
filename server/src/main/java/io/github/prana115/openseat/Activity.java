package io.github.prana115.openseat;

import java.time.Instant;

public record Activity(long id, String name, String kind, Instant at) {}
