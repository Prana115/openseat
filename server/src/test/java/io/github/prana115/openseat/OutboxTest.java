package io.github.prana115.openseat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.prana115.openseat.TestSetup.MovableClock;
import io.github.prana115.openseat.TestSetup.RecordingMailer;
import io.github.prana115.openseat.notify.Outbox;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@IntegrationTest
class OutboxTest {

    @Autowired SeatService seats;
    @Autowired Outbox outbox;
    @Autowired RecordingMailer mailer;
    @Autowired MovableClock clock;

    @Test
    void sendsOneEmailPerChangeAndRetriesWhenTheMailServerIsDown() {
        var event = seats.createEvent("Mail", "", "Here", clock.instant().plus(Duration.ofDays(30)), 1, 60);
        var a = seats.register(event, "a", "a@example.com");
        var b = seats.register(event, "b", "b@example.com");
        drain();
        assertThat(kinds(a.id())).containsExactly("CONFIRMED");
        assertThat(kinds(b.id())).containsExactly("WAITLISTED");

        mailer.down = true;
        seats.cancel(a.id());
        drain();
        assertThat(kinds(b.id())).as("nothing got through").containsExactly("WAITLISTED");

        mailer.down = false;
        drain();
        assertThat(kinds(b.id())).as("still backing off").containsExactly("WAITLISTED");

        clock.advance(Duration.ofMinutes(1));
        drain();
        drain();
        assertThat(kinds(b.id())).containsExactly("WAITLISTED", "OFFERED");
        assertThat(mailer.sent.getLast().offerExpiresAt()).isNotNull();
    }

    @Test
    void aRefusedRegistrationSendsNothing() {
        var event = seats.createEvent("Dup", "", "Here", clock.instant().plus(Duration.ofDays(30)), 5, 60);
        seats.register(event, "a", "dup@example.com");
        assertThatThrownBy(() -> seats.register(event, "a", "dup@example.com"));
        drain();
        assertThat(mailer.sent.stream().filter(m -> m.email().equals("dup@example.com"))).hasSize(1);
    }

    private void drain() {
        while (outbox.sendNext()) { }
    }

    private List<String> kinds(UUID registration) {
        return mailer.sent.stream().filter(m -> m.registrationId().equals(registration))
                .map(Outbox.Message::kind).toList();
    }
}
