# OpenSeat

Event sign-up with a waitlist that runs itself. When somebody gives up a seat, it is held for the next person in line for a limited time. If they do not claim it, it moves on. The organizer does nothing.

![A seat on offer, with a countdown and a button to claim it](docs/offer.png)

## The problem

Free events fill up on paper and then run half empty. People who cannot make it have no easy way to give the seat back, and organizers do not have time to email a waitlist one person at a time. OpenSeat makes cancelling one click and handles the rest.

## Try it

You need Docker.

```sh
docker compose up --build
```

- App: http://localhost:8080
- Organizer page: http://localhost:8080/organizer, password `local-organizer`
- Every email the app sends: http://localhost:8025

It starts with fictional events. *Capture the Flag Night* is full, with two seats on offer: open one of the "A seat opened up" emails and follow its link to claim one.

![The organizer page: seat map, roster and live activity](docs/control.png)

## How a seat moves

```mermaid
stateDiagram-v2
    [*] --> CONFIRMED: seat free, nobody waiting
    [*] --> WAITLISTED: full
    WAITLISTED --> OFFERED: seat opens, longest wait first
    OFFERED --> CONFIRMED: claimed in time
    OFFERED --> EXPIRED: deadline passes
    CONFIRMED --> CANCELLED
    WAITLISTED --> CANCELLED
    OFFERED --> CANCELLED
```

Two rules must hold however many people click at once:

1. Confirmed plus offered seats never exceed capacity.
2. Nobody is offered a seat before somebody who has waited longer.

[`SeatService`](server/src/main/java/io/github/prana115/openseat/SeatService.java) is where they live. [`ConcurrencyTest`](server/src/test/java/io/github/prana115/openseat/ConcurrencyTest.java) checks them with 200 people rushing 50 seats, and with random mixes of registering, cancelling, claiming and expiring at the same moment. Remove the row lock and it fails.

## Decisions worth explaining

| Decision | Why | What it costs |
|---|---|---|
| Lock the event row (`SELECT … FOR UPDATE`) for every seat change | "Count the seats, then act on the count" is only safe if nobody else can act in between. One lock per event is easy to reason about. | Sign-ups for the same event run one at a time. Different events do not wait for each other. |
| SQL through `JdbcClient`, not JPA | The locking is the point of the project, so it should be visible in the query. | More mapping by hand. |
| Emails go through an outbox table | The email is saved in the same transaction as the seat change, so there is never one without the other. A dead mail server delays email and never blocks sign-up. | Delivery is at least once, so a crash at the wrong moment can send a duplicate. |
| The offer sweep uses `SKIP LOCKED` | Several copies of the app can sweep together without waiting for or repeating each other's work. | None that matters here. |
| Attendees have no account | Signing up for a free event should take seconds. The link holds the registration id and an HMAC signature. | Whoever has the link controls the ticket. |
| Live updates carry no data, only "something changed" | Permissions are checked in one place, the normal request. | One extra request per update. |

## Built with

Java 21, Spring Boot 4, PostgreSQL 16, Flyway, React 19, TypeScript, Vite, Docker, GitHub Actions, JUnit with Testcontainers, Vitest, Playwright.

## Tests

```sh
cd server && mvn verify        # needs Docker for PostgreSQL
cd web && npm ci && npm test
cd web && npm run e2e          # needs docker compose up
```

For development, run `docker compose up db mail`, start the server with `OPENSEAT_TOKEN_SECRET` and `OPENSEAT_ORGANIZER_PASSWORD` set, and run `npm run dev` in `web`.

## Known limits

- One shared organizer account. Real use needs an account per organizer and events that belong to them.
- Email addresses are not verified, and sign-up has no rate limit.
- Live updates work with one copy of the app. With several, the change signal has to travel between them, for example with PostgreSQL `LISTEN/NOTIFY`.

Built by Prana with assistance from Claude Code.
