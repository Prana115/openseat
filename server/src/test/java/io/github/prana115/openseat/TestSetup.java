package io.github.prana115.openseat;

import io.github.prana115.openseat.notify.Mailer;
import io.github.prana115.openseat.notify.Outbox;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Real PostgreSQL, because the locking under test does not exist in an in-memory database. */
@TestConfiguration(proxyBeanMethods = false)
class TestSetup {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {
        return new PostgreSQLContainer("postgres:16-alpine");
    }

    @Bean
    @Primary
    MovableClock movableClock() {
        return new MovableClock();
    }

    @Bean
    @Primary
    RecordingMailer recordingMailer() {
        return new RecordingMailer();
    }

    static class MovableClock extends Clock {
        private volatile Instant now = Instant.parse("2027-01-15T15:00:00Z");

        void advance(Duration by) { now = now.plus(by); }

        @Override public Instant instant() { return now; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
    }

    static class RecordingMailer implements Mailer {
        final List<Outbox.Message> sent = new CopyOnWriteArrayList<>();
        volatile boolean down;

        @Override public void send(Outbox.Message message) {
            if (down) throw new IllegalStateException("mail server is down");
            sent.add(message);
        }
    }
}
