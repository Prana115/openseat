package io.github.prana115.openseat.notify;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Transactional outbox. The message is saved together with the seat change, then sent afterwards.
 * If the seat change rolls back, no email goes out; if the mail server is down, the seat change
 * still stands and the email is retried. Delivery is at least once.
 */
@Component
public class Outbox {

    /** Everything needed to write the email, read at send time. */
    public record Message(long id, UUID registrationId, String kind, Instant offerExpiresAt, int attempts,
                          String name, String email, String title, String location, Instant startsAt) {}

    private static final Logger log = LoggerFactory.getLogger(Outbox.class);

    private final JdbcClient db;
    private final Mailer mailer;
    private final Clock clock;

    Outbox(JdbcClient db, Mailer mailer, Clock clock) {
        this.db = db;
        this.mailer = mailer;
        this.clock = clock;
    }

    public void add(UUID registrationId, String kind, Instant offerExpiresAt, Instant now) {
        db.sql("""
                insert into outbox (registration_id, kind, offer_expires_at, next_attempt_at)
                values (:id, :kind, :expires, :now)
                """)
                .param("id", registrationId).param("kind", kind)
                .param("expires", offerExpiresAt == null ? null : Timestamp.from(offerExpiresAt),
                        java.sql.Types.TIMESTAMP)
                .param("now", Timestamp.from(now)).update();
    }

    /** Sends one due message. @return true if there was one, so the caller knows to ask again */
    @Transactional
    public boolean sendNext() {
        var now = clock.instant();
        var due = db.sql("""
                select o.id, o.registration_id, o.kind, o.offer_expires_at, o.attempts,
                       r.name, r.email, e.title, e.location, e.starts_at
                from outbox o
                join registrations r on r.id = o.registration_id
                join events e on e.id = r.event_id
                where o.sent_at is null and o.next_attempt_at <= :now
                order by o.id limit 1
                for update of o skip locked
                """).param("now", Timestamp.from(now)).query(Message.class).optional();
        if (due.isEmpty()) return false;

        var message = due.get();
        try {
            mailer.send(message);
            db.sql("update outbox set sent_at = :now where id = :id")
                    .param("now", Timestamp.from(now)).param("id", message.id()).update();
        } catch (RuntimeException e) {
            // 1, 2, 4 ... minutes, at most about an hour. The row stays until it is sent.
            var wait = Duration.ofMinutes(1L << Math.min(message.attempts(), 6));
            log.warn("Could not send message {}, trying again in {}: {}", message.id(), wait, e.getMessage());
            db.sql("update outbox set attempts = attempts + 1, next_attempt_at = :next where id = :id")
                    .param("next", Timestamp.from(now.plus(wait))).param("id", message.id()).update();
        }
        return true;
    }
}
