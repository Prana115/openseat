package io.github.prana115.openseat;

/** Failures a caller can do something about. The web layer turns them into HTTP responses. */
public final class Problems {
    private Problems() {}

    public static class NotFound extends RuntimeException {
        public NotFound(String message) { super(message); }
    }

    public static class Conflict extends RuntimeException {
        public Conflict(String message) { super(message); }
    }
}
