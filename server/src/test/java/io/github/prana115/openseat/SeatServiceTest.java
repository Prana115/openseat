package io.github.prana115.openseat;

import static io.github.prana115.openseat.Status.CANCELLED;
import static io.github.prana115.openseat.Status.CONFIRMED;
import static io.github.prana115.openseat.Status.EXPIRED;
import static io.github.prana115.openseat.Status.OFFERED;
import static io.github.prana115.openseat.Status.WAITLISTED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.prana115.openseat.Problems.Conflict;
import io.github.prana115.openseat.TestSetup.MovableClock;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@IntegrationTest
class SeatServiceTest {

    @Autowired SeatService seats;
    @Autowired OfferSweeper sweeper;
    @Autowired RegistrationRepository registrations;
    @Autowired MovableClock clock;

    @Test
    void fillsSeatsThenStartsALine() {
        var event = event(2);
        assertThat(join(event, "a").status()).isEqualTo(CONFIRMED);
        assertThat(join(event, "b").status()).isEqualTo(CONFIRMED);
        var c = join(event, "c");
        var d = join(event, "d");
        assertThat(c.status()).isEqualTo(WAITLISTED);
        assertThat(registrations.placeInLine(c)).isEqualTo(1);
        assertThat(registrations.placeInLine(d)).isEqualTo(2);
    }

    @Test
    void aCancelledSeatIsOfferedToWhoeverWaitedLongest() {
        var event = event(1);
        var a = join(event, "a");
        var b = join(event, "b");
        var c = join(event, "c");

        seats.cancel(a.id());

        assertThat(now(b)).isEqualTo(OFFERED);
        assertThat(now(c)).isEqualTo(WAITLISTED);
        assertThat(seats.accept(b.id()).status()).isEqualTo(CONFIRMED);
    }

    @Test
    void aSeatOnOfferCannotBeTakenByANewcomer() {
        var event = event(1);
        var a = join(event, "a");
        join(event, "b");
        seats.cancel(a.id());

        assertThat(join(event, "newcomer").status()).isEqualTo(WAITLISTED);
    }

    @Test
    void anUnclaimedOfferMovesDownTheLine() {
        var event = event(1);
        var a = join(event, "a");
        var b = join(event, "b");
        var c = join(event, "c");
        seats.cancel(a.id());

        clock.advance(Duration.ofMinutes(59));
        sweeper.sweep();
        assertThat(now(b)).isEqualTo(OFFERED);

        clock.advance(Duration.ofMinutes(1));
        sweeper.sweep();
        assertThat(now(b)).isEqualTo(EXPIRED);
        assertThat(now(c)).isEqualTo(OFFERED);
    }

    @Test
    void acceptingTooLateFailsEvenIfTheSweepHasNotRunYet() {
        var event = event(1);
        var a = join(event, "a");
        var b = join(event, "b");
        var c = join(event, "c");
        seats.cancel(a.id());
        clock.advance(Duration.ofMinutes(61));

        assertThat(seats.accept(b.id()).status()).isEqualTo(EXPIRED);
        assertThat(now(c)).isEqualTo(OFFERED);
    }

    @Test
    void acceptAndCancelCanBeRepeatedSafely() {
        var event = event(1);
        var a = join(event, "a");
        var b = join(event, "b");
        seats.cancel(a.id());
        assertThat(seats.cancel(a.id()).status()).isEqualTo(CANCELLED);
        seats.accept(b.id());
        assertThat(seats.accept(b.id()).status()).isEqualTo(CONFIRMED);
    }

    @Test
    void oneLiveRegistrationPerEmailButYouCanComeBack() {
        var event = event(5);
        var first = seats.register(event, "Ana", "ana@example.com");
        assertThatThrownBy(() -> seats.register(event, "Ana", "ANA@example.com")).isInstanceOf(Conflict.class);

        seats.cancel(first.id());
        assertThat(seats.register(event, "Ana", "ana@example.com").status()).isEqualTo(CONFIRMED);
    }

    @Test
    void addingCapacityOffersTheNewSeatsInOrder() {
        var event = event(1);
        join(event, "a");
        var b = join(event, "b");
        var c = join(event, "c");
        var d = join(event, "d");

        seats.changeCapacity(event, 3);

        assertThat(now(b)).isEqualTo(OFFERED);
        assertThat(now(c)).isEqualTo(OFFERED);
        assertThat(now(d)).isEqualTo(WAITLISTED);
        assertThatThrownBy(() -> seats.changeCapacity(event, 2)).isInstanceOf(Conflict.class);
    }

    @Test
    void anOfferNeverOutlivesTheStartOfTheEvent() {
        var starts = clock.instant().plus(Duration.ofMinutes(20));
        var event = seats.createEvent("Soon", "", "Here", starts, 1, 60);
        var a = join(event, "a");
        var b = join(event, "b");
        seats.cancel(a.id());
        assertThat(registrations.find(b.id()).orElseThrow().offerExpiresAt()).isEqualTo(starts);

        clock.advance(Duration.ofMinutes(20));
        assertThatThrownBy(() -> join(event, "late")).isInstanceOf(Conflict.class);
    }

    @Test
    void onlyConfirmedPeopleCanCheckInAndThenTheyCannotCancel() {
        var event = event(1);
        var a = join(event, "a");
        var b = join(event, "b");
        assertThatThrownBy(() -> seats.checkIn(b.id())).isInstanceOf(Conflict.class);
        assertThat(seats.checkIn(a.id()).checkedInAt()).isNotNull();
        assertThatThrownBy(() -> seats.cancel(a.id())).isInstanceOf(Conflict.class);
    }

    private UUID event(int capacity) {
        return seats.createEvent("Test", "", "Here", clock.instant().plus(Duration.ofDays(30)), capacity, 60);
    }

    private Registration join(UUID event, String who) {
        return seats.register(event, who, who + "@example.com");
    }

    private Status now(Registration r) {
        return registrations.find(r.id()).orElseThrow().status();
    }
}
