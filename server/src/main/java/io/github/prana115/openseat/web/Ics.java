package io.github.prana115.openseat.web;

import io.github.prana115.openseat.EventSummary;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/** Writes one event as an iCalendar file (RFC 5545), which every common calendar app can open. */
final class Ics {

    private static final DateTimeFormatter UTC =
            DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);
    private static final int MAX_LINE_BYTES = 75;

    private Ics() {}

    /** There is no end time because events do not have one yet. */
    static String event(UUID registrationId, EventSummary event, String url, Instant now) {
        var out = new StringBuilder();
        line(out, "BEGIN:VCALENDAR");
        line(out, "VERSION:2.0");
        line(out, "PRODID:-//OpenSeat//EN");
        line(out, "BEGIN:VEVENT");
        // The same id every time, so adding it twice updates the entry instead of copying it.
        line(out, "UID:" + registrationId + "@openseat");
        line(out, "DTSTAMP:" + UTC.format(now));
        line(out, "DTSTART:" + UTC.format(event.startsAt()));
        line(out, "SUMMARY:" + escape(event.title()));
        line(out, "LOCATION:" + escape(event.location()));
        line(out, "DESCRIPTION:" + escape(event.description()));
        line(out, "URL:" + url);
        line(out, "END:VEVENT");
        line(out, "END:VCALENDAR");
        return out.toString();
    }

    /** Commas, semicolons and line breaks have a meaning in this format, so text must escape them. */
    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,")
                .replace("\r\n", "\\n").replace("\n", "\\n").replace("\r", "\\n");
    }

    /**
     * Lines may hold 75 bytes. A longer one continues on the next line after a space. Counts bytes
     * but only breaks between characters, so an accented letter or emoji is never cut in half.
     */
    private static void line(StringBuilder out, String text) {
        int bytes = 0;
        for (int i = 0; i < text.length(); ) {
            var character = Character.toString(text.codePointAt(i));
            int size = character.getBytes(StandardCharsets.UTF_8).length;
            if (bytes + size > MAX_LINE_BYTES) {
                out.append("\r\n ");
                bytes = 1;
            }
            out.append(character);
            bytes += size;
            i += character.length();
        }
        out.append("\r\n");
    }
}
