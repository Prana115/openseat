package io.github.prana115.openseat.notify;

import io.github.prana115.openseat.TicketTokens;
import io.github.prana115.openseat.config.OpenSeatProperties;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
class SmtpMailer implements Mailer {

    private static final DateTimeFormatter WHEN =
            DateTimeFormatter.ofPattern("EEEE, MMMM d 'at' h:mm a z", Locale.CANADA)
                    .withZone(ZoneId.of("America/Toronto"));

    private final JavaMailSender sender;
    private final TicketTokens tokens;
    private final OpenSeatProperties props;

    SmtpMailer(JavaMailSender sender, TicketTokens tokens, OpenSeatProperties props) {
        this.sender = sender;
        this.tokens = tokens;
        this.props = props;
    }

    @Override
    public void send(Outbox.Message m) {
        var mail = new SimpleMailMessage();
        mail.setFrom("OpenSeat <no-reply@openseat.example>");
        mail.setTo(m.email());
        mail.setSubject(subject(m));
        mail.setText("""
                Hi %s,

                %s

                %s
                %s, %s

                See or change your registration: %s/t/%s
                """.formatted(m.name(), body(m), m.title(), when(m.startsAt()), m.location(),
                props.publicUrl(), tokens.issue(m.registrationId())));
        sender.send(mail);
    }

    private static String subject(Outbox.Message m) {
        return switch (m.kind()) {
            case "CONFIRMED", "CLAIMED" -> "You have a seat: " + m.title();
            case "WAITLISTED" -> "You are on the waitlist: " + m.title();
            case "OFFERED" -> "A seat opened up, claim it by " + when(m.offerExpiresAt());
            case "EXPIRED" -> "Your offered seat went to the next person";
            default -> "Registration cancelled: " + m.title();
        };
    }

    private static String body(Outbox.Message m) {
        return switch (m.kind()) {
            case "CONFIRMED", "CLAIMED" ->
                    "Your seat is confirmed. If your plans change, please cancel so somebody else can come.";
            case "WAITLISTED" -> "The event is full, so you are in line. We will email you when a seat is yours to claim.";
            case "OFFERED" -> "A seat opened up and it is being held for you until " + when(m.offerExpiresAt())
                    + ". Open the link below to claim it.";
            case "EXPIRED" -> "The time to claim your seat ran out, so it went to the next person in line. "
                    + "You can register again to rejoin the line.";
            default -> "Your registration is cancelled. Thanks for letting us know.";
        };
    }

    private static String when(Instant instant) {
        return WHEN.format(instant);
    }
}
