package io.github.prana115.openseat.config;

import io.github.prana115.openseat.EventRepository;
import io.github.prana115.openseat.SeatService;
import java.time.Clock;
import java.time.Duration;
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
    private final Clock clock;

    DemoData(SeatService seats, EventRepository events, Clock clock) {
        this.seats = seats;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public void run(String... args) {
        if (!events.all().isEmpty()) return;
        var now = clock.instant();

        var ctf = seats.createEvent("Capture the Flag Night",
                "Teams of three, six challenges, no experience needed. Bring a laptop.",
                "Science Building, Room 1E1", now.plus(Duration.ofDays(6)), 24, 120);
        for (var person : PEOPLE) register(ctf, person);

        var portfolio = seats.createEvent("Portfolio Review Drop-in",
                "Fifteen minutes with a working designer. Bring one project you want feedback on.",
                "Library, Floor 2", now.plus(Duration.ofDays(9)), 12, 60);
        for (int i = 0; i < 7; i++) register(portfolio, PEOPLE[i]);

        seats.createEvent("Intro to Git, Hands On",
                "From first commit to first pull request in ninety minutes.",
                "Bricker Academic, Room 201", now.plus(Duration.ofDays(13)), 30, 240);
    }

    private void register(java.util.UUID event, String name) {
        seats.register(event, name, name.toLowerCase().replace(' ', '.') + "@example.com");
    }
}
