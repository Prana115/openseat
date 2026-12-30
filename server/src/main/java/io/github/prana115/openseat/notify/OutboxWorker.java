package io.github.prana115.openseat.notify;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class OutboxWorker {

    private final Outbox outbox;

    OutboxWorker(Outbox outbox) {
        this.outbox = outbox;
    }

    @Scheduled(fixedDelay = 2000)
    void run() {
        while (outbox.sendNext()) {
            // drain everything that is due
        }
    }
}
