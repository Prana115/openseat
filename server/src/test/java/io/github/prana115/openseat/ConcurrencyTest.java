package io.github.prana115.openseat;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.prana115.openseat.TestSetup.MovableClock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** The rules in SeatService, checked while many people act at the same moment. */
@IntegrationTest
class ConcurrencyTest {

    @Autowired SeatService seats;
    @Autowired OfferSweeper sweeper;
    @Autowired RegistrationRepository registrations;
    @Autowired MovableClock clock;

    @Test
    void twoHundredPeopleRushFiftySeats() throws Exception {
        var event = event(50);
        together(IntStream.range(0, 200)
                .<Callable<?>>mapToObj(i -> () -> seats.register(event, "p" + i, "p" + i + "@example.com"))
                .toList());

        var roster = registrations.roster(event);
        assertThat(roster).hasSize(200);
        // Exactly the first fifty in line have seats: none oversold, none skipped.
        assertThat(roster.subList(0, 50)).allMatch(r -> r.status() == Status.CONFIRMED);
        assertThat(roster.subList(50, 200)).allMatch(r -> r.status() == Status.WAITLISTED);
    }

    @Test
    void theSameEmailTwentyTimesAtOnceRegistersOnce() throws Exception {
        var event = event(50);
        var results = together(IntStream.range(0, 20)
                .<Callable<?>>mapToObj(i -> () -> seats.register(event, "same", "same@example.com"))
                .toList());
        assertThat(results.stream().filter(e -> e == null)).hasSize(1);
        assertThat(results.stream().filter(e -> e != null)).allMatch(e -> e instanceof Problems.Conflict);
        assertThat(registrations.roster(event)).hasSize(1);
    }

    @Test
    void sweepsRunningTogetherOfferEachSeatOnce() throws Exception {
        var event = event(5);
        var ids = new ArrayList<UUID>();
        for (int i = 0; i < 20; i++) ids.add(seats.register(event, "p" + i, "p" + i + "@example.com").id());
        for (int i = 0; i < 5; i++) seats.cancel(ids.get(i)); // offers go to 5..9
        clock.advance(Duration.ofMinutes(60));

        var errors = together(IntStream.range(0, 8).<Callable<?>>mapToObj(i -> () -> {
            sweeper.sweep();
            return null;
        }).toList());

        assertThat(errors).containsOnlyNulls();
        var status = registrations.roster(event).stream().map(Registration::status).toList();
        assertThat(status.subList(5, 10)).containsOnly(Status.EXPIRED);
        assertThat(status.subList(10, 15)).containsOnly(Status.OFFERED);
        assertThat(status.subList(15, 20)).containsOnly(Status.WAITLISTED);
    }

    @Test
    void randomMixOfActionsNeverBreaksTheRules() throws Exception {
        var random = new Random(42);
        var event = event(10);
        for (int i = 0; i < 40; i++) seats.register(event, "s" + i, "s" + i + "@example.com");

        for (int round = 0; round < 15; round++) {
            var live = registrations.roster(event).stream().filter(r -> r.status().isLive()).toList();
            var actions = new ArrayList<Callable<?>>();
            for (int i = 0; i < 30; i++) {
                var target = live.get(random.nextInt(live.size())).id();
                var name = "r" + round + "x" + i;
                switch (random.nextInt(4)) {
                    case 0 -> actions.add(() -> seats.register(event, name, name + "@example.com"));
                    case 1 -> actions.add(() -> seats.cancel(target));
                    case 2 -> actions.add(() -> seats.accept(target));
                    default -> actions.add(() -> { sweeper.sweep(); return null; });
                }
            }
            var unexpected = together(actions).stream()
                    .filter(e -> e != null && !(e instanceof Problems.Conflict)).toList();
            assertThat(unexpected).as("only polite refusals, no deadlocks or crashes").isEmpty();

            var roster = registrations.roster(event);
            var held = roster.stream().filter(r -> r.status().holdsSeat()).toList();
            var waiting = roster.stream().filter(r -> r.status() == Status.WAITLISTED).toList();
            assertThat(held).hasSizeLessThanOrEqualTo(10);
            if (!waiting.isEmpty()) {
                assertThat(held).as("no seat sits empty while somebody waits").hasSize(10);
                long lastSeated = held.stream().mapToLong(Registration::queueNo).max().orElseThrow();
                assertThat(waiting).as("nobody was overtaken").allMatch(r -> r.queueNo() > lastSeated);
            }
            clock.advance(Duration.ofMinutes(25));
        }
    }

    /** Starts every action at the same moment. Returns what each one threw, or null. */
    private List<Throwable> together(List<Callable<?>> actions) throws Exception {
        var start = new CountDownLatch(1);
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var futures = actions.stream().map(action -> pool.submit(() -> {
                start.await();
                try {
                    action.call();
                    return (Throwable) null;
                } catch (Exception e) {
                    return e;
                }
            })).toList();
            start.countDown();
            var results = new ArrayList<Throwable>();
            for (var f : futures) results.add(f.get());
            return results;
        }
    }

    private UUID event(int capacity) {
        return seats.createEvent("Rush", "", "Here", clock.instant().plus(Duration.ofDays(30)), capacity, 60);
    }
}
