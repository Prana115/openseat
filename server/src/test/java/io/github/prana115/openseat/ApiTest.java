package io.github.prana115.openseat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.prana115.openseat.TestSetup.MovableClock;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class ApiTest {

    @Autowired MockMvc mvc;
    @Autowired SeatService seats;
    @Autowired TicketTokens tokens;
    @Autowired MovableClock clock;

    UUID event;

    @BeforeEach
    void createEvent() {
        event = seats.createEvent("API", "", "Here", clock.instant().plus(Duration.ofDays(30)), 1, 60);
    }

    @Test
    void registeringReturnsATicketWhoseTokenWorks() throws Exception {
        mvc.perform(post("/api/events/{id}/registrations", event).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Ana\",\"email\":\"ana@example.com\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        var second = seats.register(event, "Bo", "bo@example.com");
        mvc.perform(get("/api/registrations/{token}", tokens.issue(second.id())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.placeInLine").value(1))
                .andExpect(jsonPath("$.email").doesNotExist());
    }

    @Test
    void badInputGetsAReadableMessage() throws Exception {
        mvc.perform(post("/api/events/{id}/registrations", event).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Ana\",\"email\":\"nope\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Enter a valid email"));
    }

    @Test
    void aTokenForSomebodyElseCannotBeForged() throws Exception {
        var a = seats.register(event, "a", "a@example.com");
        var b = seats.register(event, "b", "b@example.com");
        var signatureOfA = tokens.issue(a.id()).split("\\.")[1];

        for (var forged : new String[] {b.id().toString(), b.id() + "." + signatureOfA, "junk", b.id() + "."}) {
            mvc.perform(post("/api/registrations/{token}/cancel", forged)).andExpect(status().isNotFound());
        }
    }

    @Test
    void organizerEndpointsNeedASessionAndACsrfToken() throws Exception {
        var path = "/api/organizer/events/" + event;
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).with(user("organizer"))).andExpect(status().isOk());

        var change = "{\"capacity\":3}";
        mvc.perform(patch(path + "/capacity").with(user("organizer"))
                .contentType(MediaType.APPLICATION_JSON).content(change)).andExpect(status().isForbidden());
        mvc.perform(patch(path + "/capacity").with(user("organizer")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(change)).andExpect(status().isOk());
    }

    @Test
    void loginChecksThePassword() throws Exception {
        mvc.perform(post("/api/auth/login").with(csrf()).param("username", "organizer").param("password", "wrong"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").with(csrf()).param("username", "organizer").param("password", "test-password"))
                .andExpect(status().isNoContent());
    }

    @Test
    void publicPagesNeverShowWhoIsComing() throws Exception {
        seats.register(event, "Private Person", "private@example.com");
        mvc.perform(get("/api/events/{id}", event))
                .andExpect(content().string(not(containsString("Private Person"))));
    }

    @Test
    void theCsvCannotSmuggleASpreadsheetFormula() throws Exception {
        seats.register(event, "=HYPERLINK(\"http://evil.example\")", "x@example.com");
        var csv = mvc.perform(get("/api/organizer/events/{id}/roster.csv", event).with(user("organizer")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(csv).contains("\"'=HYPERLINK(\"\"http://evil.example\"\")\"");
    }

    @Test
    void aConfirmedSeatCanBeAddedToACalendar() throws Exception {
        var starts = clock.instant().plus(Duration.ofDays(3));
        var description = "Caf\u00e9 night; bring a laptop, a charger and a friend who likes puzzles \ud83e\udde9\nDoors at six";
        var talk = seats.createEvent("Talks, demos", description, "Room 1", starts, 1, 60);
        var ana = tokens.issue(seats.register(talk, "Ana", "ana@example.com").id());
        var bo = tokens.issue(seats.register(talk, "Bo", "bo@example.com").id());

        var file = mvc.perform(get("/api/registrations/{token}/calendar.ics", ana))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/calendar;charset=UTF-8"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(file.split("\r\n")).allMatch(line -> line.getBytes(StandardCharsets.UTF_8).length <= 75);
        assertThat(file.replace("\r\n ", ""))
                .contains("SUMMARY:Talks\\, demos\r\n")
                .contains("DESCRIPTION:" + description.replace(";", "\\;").replace(",", "\\,").replace("\n", "\\n") + "\r\n")
                .contains("DTSTART:" + DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")
                        .withZone(ZoneOffset.UTC).format(starts))
                .doesNotContain(ana);

        mvc.perform(get("/api/registrations/{token}/calendar.ics", bo))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Only a confirmed seat can be added to a calendar."));
    }
}
