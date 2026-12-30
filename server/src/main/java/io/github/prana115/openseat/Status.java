package io.github.prana115.openseat;

public enum Status {
    /** Has a seat. */
    CONFIRMED,
    /** In line, no seat. */
    WAITLISTED,
    /** A seat is being held for them until the offer expires. */
    OFFERED,
    /** Gave up their seat or place in line. */
    CANCELLED,
    /** Did not claim an offered seat in time. */
    EXPIRED;

    /** A held seat cannot be given to anybody else. */
    public boolean holdsSeat() {
        return this == CONFIRMED || this == OFFERED;
    }

    public boolean isLive() {
        return holdsSeat() || this == WAITLISTED;
    }
}
