package io.github.prana115.openseat.config;

import io.github.prana115.openseat.EventRepository;
import io.github.prana115.openseat.RegistrationRepository;
import io.github.prana115.openseat.SeatService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Fictional events and people for trying the app out. Only with the "demo" profile. */
@Component
@Profile("demo")
class DemoData implements CommandLineRunner {

    private static final String[] PEOPLE = {
            "Amara Osei", "Ben Tran", "Chloe Martin", "Dev Patel", "Elena Rossi", "Farah Khan", "Gabe Wilson",
            "Hana Sato", "Isaac Cohen", "Jaya Nair", "Kofi Mensah", "Lena Fischer", "Mateo Cruz", "Nora Ali",
            "Owen Clarke", "Priya Shah", "Quinn Baker", "Rosa Diaz", "Sam Lee", "Tara Singh", "Umar Farouk",
            "Vera Novak", "Will Chen", "Xena Papas", "Yusuf Demir", "Zoe Adams", "Arlo Reid", "Bea Santos"};

    private final SeatService seats;
    private final EventRepository events;
    private final RegistrationRepository registrations;
    private final Clock clock;

    DemoData(SeatService seats, EventRepository events, RegistrationRepository registrations, Clock clock) {
        this.seats = seats;
        this.events = events;
        this.registrations = registrations;
        this.clock = clock;
    }

    @Override
    public void run(String... args) {
        if (!events.all().isEmpty()) return;

        var ctf = seats.createEvent("Capture the Flag Night",
                "Teams of three, six challenges, no experience needed. Bring a laptop.",
                "Science Building, Room 1E1", evening(6), 24, 120);
        for (var person : PEOPLE) register(ctf, person);
        // Two people drop out, so there are offers waiting to be claimed.
        registrations.roster(ctf).stream().skip(3).limit(2).forEach(r -> seats.cancel(r.id()));

        var portfolio = seats.createEvent("Portfolio Review Drop-in",
                "Fifteen minutes with a working designer. Bring one project you want feedback on.",
                "Library, Floor 2", evening(9), 12, 60);
        for (int i = 0; i < 7; i++) register(portfolio, PEOPLE[i]);

        seats.createEvent("Intro to Git, Hands On",
                "From first commit to first pull request in ninety minutes.",
                "Main Hall, Room 201", evening(13), 30, 240);
    }

    private Instant evening(int daysAhead) {
        return LocalDate.now(clock).plusDays(daysAhead).atTime(18, 0).atZone(ZoneId.of("America/Toronto")).toInstant();
    }

    private void register(UUID event, String name) {
        seats.register(event, name, name.toLowerCase().replace(' ', '.') + "@example.com");
    }
}
