package io.github.prana115.openseat;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Takes back seats that were offered but never claimed. One short transaction per event. */
@Component
public class OfferSweeper {

    private final SeatService seats;

    OfferSweeper(SeatService seats) {
        this.seats = seats;
    }

    @Scheduled(fixedDelayString = "${openseat.sweep-interval}")
    public void sweep() {
        while (seats.sweepOneEvent()) {
            // keep going until no event has an overdue offer
        }
    }
}
