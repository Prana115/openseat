package io.github.prana115.openseat;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class RegistrationRepository {

    private static final String SELECT = """
            select id, event_id, queue_no, name, email, status, offer_expires_at, checked_in_at, created_at
            from registrations
            """;

    private final JdbcClient db;

    RegistrationRepository(JdbcClient db) {
        this.db = db;
    }

    void insert(UUID id, UUID eventId, String name, String email, Status status, Instant now) {
        db.sql("""
                insert into registrations (id, event_id, name, email, status, created_at)
                values (:id, :eventId, :name, :email, :status, :now)
                """)
                .param("id", id).param("eventId", eventId).param("name", name).param("email", email)
                .param("status", status.name()).param("now", Timestamp.from(now))
                .update();
    }

    public Optional<Registration> find(UUID id) {
        return db.sql(SELECT + " where id = :id").param("id", id).query(Registration.class).optional();
    }

    public List<Registration> roster(UUID eventId) {
        return db.sql(SELECT + " where event_id = :eventId order by queue_no")
                .param("eventId", eventId).query(Registration.class).list();
    }

    int seatsHeld(UUID eventId) {
        return count("event_id = :eventId and status in ('CONFIRMED', 'OFFERED')", eventId);
    }

    int waiting(UUID eventId) {
        return count("event_id = :eventId and status = 'WAITLISTED'", eventId);
    }

    /** 1 means next in line. */
    public int placeInLine(Registration r) {
        return db.sql("""
                select count(*) from registrations
                where event_id = :eventId and status = 'WAITLISTED' and queue_no <= :queueNo
                """)
                .param("eventId", r.eventId()).param("queueNo", r.queueNo())
                .query(Integer.class).single();
    }

    List<Registration> nextInLine(UUID eventId, int limit) {
        return db.sql(SELECT + """
                 where event_id = :eventId and status = 'WAITLISTED'
                order by queue_no limit :limit
                """)
                .param("eventId", eventId).param("limit", limit)
                .query(Registration.class).list();
    }

    List<Registration> overdueOffers(UUID eventId, Instant now) {
        return db.sql(SELECT + """
                 where event_id = :eventId and status = 'OFFERED' and offer_expires_at <= :now
                order by queue_no
                """)
                .param("eventId", eventId).param("now", Timestamp.from(now))
                .query(Registration.class).list();
    }

    void setStatus(UUID id, Status status, Instant offerExpiresAt) {
        db.sql("update registrations set status = :status, offer_expires_at = :expires where id = :id")
                .param("status", status.name())
                .param("expires", offerExpiresAt == null ? null : Timestamp.from(offerExpiresAt),
                        java.sql.Types.TIMESTAMP)
                .param("id", id)
                .update();
    }

    void checkIn(UUID id, Instant now) {
        db.sql("update registrations set checked_in_at = :now where id = :id")
                .param("now", Timestamp.from(now)).param("id", id).update();
    }

    void log(UUID eventId, UUID registrationId, String kind, Instant now) {
        db.sql("insert into activity (event_id, registration_id, kind, at) values (:eventId, :id, :kind, :now)")
                .param("eventId", eventId).param("id", registrationId)
                .param("kind", kind).param("now", Timestamp.from(now)).update();
    }

    public List<Activity> recentActivity(UUID eventId, int limit) {
        return db.sql("""
                select a.id, r.name, a.kind, a.at
                from activity a join registrations r on r.id = a.registration_id
                where a.event_id = :eventId order by a.id desc limit :limit
                """)
                .param("eventId", eventId).param("limit", limit).query(Activity.class).list();
    }

    private int count(String where, UUID eventId) {
        return db.sql("select count(*) from registrations where " + where)
                .param("eventId", eventId).query(Integer.class).single();
    }
}
