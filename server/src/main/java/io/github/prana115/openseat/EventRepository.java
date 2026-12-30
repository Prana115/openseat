package io.github.prana115.openseat;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class EventRepository {

    private static final String SUMMARY = """
            select e.id, e.title, e.description, e.location, e.starts_at, e.capacity, e.offer_minutes,
                   count(r.id) filter (where r.status = 'CONFIRMED')      as confirmed,
                   count(r.id) filter (where r.status = 'OFFERED')        as offered,
                   count(r.id) filter (where r.status = 'WAITLISTED')     as waitlisted,
                   count(r.id) filter (where r.checked_in_at is not null) as checked_in
            from events e left join registrations r on r.event_id = e.id
            """;

    private final JdbcClient db;

    EventRepository(JdbcClient db) {
        this.db = db;
    }

    void insert(Event e, Instant now) {
        db.sql("""
                insert into events (id, title, description, location, starts_at, capacity, offer_minutes, created_at)
                values (:id, :title, :description, :location, :startsAt, :capacity, :offerMinutes, :now)
                """)
                .param("id", e.id()).param("title", e.title()).param("description", e.description())
                .param("location", e.location()).param("startsAt", Timestamp.from(e.startsAt()))
                .param("capacity", e.capacity()).param("offerMinutes", e.offerMinutes())
                .param("now", Timestamp.from(now))
                .update();
    }

    /**
     * Locks the event row until the transaction ends. Everything that changes who holds a seat
     * goes through here first, so those changes happen one at a time per event.
     */
    Optional<Event> lock(UUID id) {
        return db.sql("""
                select id, title, description, location, starts_at, capacity, offer_minutes
                from events where id = :id for update
                """).param("id", id).query(Event.class).optional();
    }

    /**
     * Locks one event that has an overdue offer. SKIP LOCKED means two app instances running the
     * sweep pick different events instead of queueing behind each other.
     */
    Optional<Event> lockOneWithOverdueOffer(Instant now) {
        return db.sql("""
                select id, title, description, location, starts_at, capacity, offer_minutes
                from events e
                where exists (select 1 from registrations r
                              where r.event_id = e.id and r.status = 'OFFERED' and r.offer_expires_at <= :now)
                limit 1
                for update skip locked
                """).param("now", Timestamp.from(now)).query(Event.class).optional();
    }

    void updateCapacity(UUID id, int capacity) {
        db.sql("update events set capacity = :capacity where id = :id")
                .param("capacity", capacity).param("id", id).update();
    }

    public Optional<EventSummary> summary(UUID id) {
        return db.sql(SUMMARY + " where e.id = :id group by e.id")
                .param("id", id).query(EventSummary.class).optional();
    }

    public List<EventSummary> upcoming(Instant now) {
        return db.sql(SUMMARY + " where e.starts_at > :now group by e.id order by e.starts_at")
                .param("now", Timestamp.from(now)).query(EventSummary.class).list();
    }

    public List<EventSummary> all() {
        return db.sql(SUMMARY + " group by e.id order by e.starts_at desc").query(EventSummary.class).list();
    }
}
