package io.github.prana115.openseat.web;

import io.github.prana115.openseat.SeatService.EventChanged;
import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Tells open pages that an event changed, over server-sent events. The message carries no data:
 * the page fetches again through the normal endpoint, so this channel can never show somebody
 * something they are not allowed to see.
 *
 * <p>Connections live in this process's memory, so this works for a single app instance.
 */
@Component
public class LiveUpdates {

    private final Map<UUID, Set<SseEmitter>> open = new ConcurrentHashMap<>();

    SseEmitter subscribe(UUID eventId) {
        var emitter = new SseEmitter(0L); // no timeout; the heartbeat finds dead connections
        open.computeIfAbsent(eventId, id -> ConcurrentHashMap.newKeySet()).add(emitter);
        Runnable forget = () -> open.computeIfPresent(eventId, (id, set) -> {
            set.remove(emitter);
            return set.isEmpty() ? null : set;
        });
        emitter.onCompletion(forget);
        emitter.onError(e -> forget.run());
        send(emitter, SseEmitter.event().comment("connected"));
        return emitter;
    }

    /** After commit, so a page that fetches straight away sees the new state. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void onChange(EventChanged change) {
        for (var emitter : open.getOrDefault(change.eventId(), Set.of())) {
            send(emitter, SseEmitter.event().name("changed").data(""));
        }
    }

    @Scheduled(fixedDelay = 25_000)
    void heartbeat() {
        open.values().forEach(set -> set.forEach(e -> send(e, SseEmitter.event().comment("ping"))));
    }

    private static void send(SseEmitter emitter, SseEmitter.SseEventBuilder message) {
        try {
            emitter.send(message);
        } catch (IOException | IllegalStateException gone) {
            emitter.completeWithError(gone);
        }
    }
}
