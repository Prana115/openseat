create table events (
    id             uuid primary key,
    title          text        not null,
    description    text        not null,
    location       text        not null,
    starts_at      timestamptz not null,
    capacity       int         not null check (capacity > 0),
    -- how long somebody from the waitlist has to claim a seat they are offered
    offer_minutes  int         not null check (offer_minutes > 0),
    created_at     timestamptz not null
);

create table registrations (
    id               uuid primary key,
    event_id         uuid        not null references events (id),
    -- Assigned while the event row is locked, so within one event it is arrival order.
    queue_no         bigint generated always as identity,
    name             text        not null,
    email            text        not null,
    status           text        not null
        check (status in ('CONFIRMED', 'WAITLISTED', 'OFFERED', 'CANCELLED', 'EXPIRED')),
    offer_expires_at timestamptz,
    checked_in_at    timestamptz,
    created_at       timestamptz not null,
    -- An offer always has a deadline, and nothing else does.
    check ((status = 'OFFERED') = (offer_expires_at is not null))
);

-- One live registration per person per event. Cancelled and expired rows are kept as
-- history, so somebody who dropped out can sign up again.
create unique index one_live_registration_per_email
    on registrations (event_id, lower(email))
    where status in ('CONFIRMED', 'WAITLISTED', 'OFFERED');

create index registrations_by_queue on registrations (event_id, status, queue_no);
create index offers_by_deadline on registrations (offer_expires_at) where status = 'OFFERED';

-- Append-only history of every status change. Feeds the organizer's activity log.
create table activity (
    id              bigint generated always as identity primary key,
    event_id        uuid        not null references events (id),
    registration_id uuid        not null references registrations (id),
    kind            text        not null,
    at              timestamptz not null
);
create index activity_by_event on activity (event_id, id desc);

-- Transactional outbox: written in the same transaction as the status change it describes.
create table outbox (
    id              bigint generated always as identity primary key,
    registration_id uuid        not null references registrations (id),
    kind            text        not null,
    offer_expires_at timestamptz,
    attempts        int         not null default 0,
    next_attempt_at timestamptz not null,
    sent_at         timestamptz
);
create index outbox_pending on outbox (next_attempt_at) where sent_at is null;
