package com.campusconnect.controller;

import com.campusconnect.IntegrationTest;
import com.campusconnect.entity.*;
import com.campusconnect.repository.ClubRepository;
import com.campusconnect.repository.EventRepository;
import com.campusconnect.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Public event listing order and pagination, end to end against PostgreSQL.
 * Sorting must happen in the database across all pages, and pages must be
 * stable when several events share a date and start time.
 */
@IntegrationTest
@AutoConfigureMockMvc
@Transactional
class EventListingIntegrationTest {

    /** Unique keyword so events created by other tests never interfere. */
    private static final String KEYWORD = "Orderingcheck";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private ClubRepository clubRepository;
    @Autowired
    private EventRepository eventRepository;

    private final List<Long> expectedAscending = new ArrayList<>();

    @BeforeEach
    void setUp() {
        User organizer = userRepository.save(User.builder()
                .name("Organizer").email("listing-organizer@campus.edu").password("x").role(Role.ORGANIZER).build());
        Club club = clubRepository.save(Club.builder().name("Listing Club").organizer(organizer).build());
        LocalDate base = LocalDate.now().plusDays(5);

        // Saved deliberately out of date order. Three events tie on date and time.
        Event later = event(club, base.plusDays(2), LocalTime.of(9, 0));
        Event tieA = event(club, base, LocalTime.of(10, 0));
        Event tieB = event(club, base, LocalTime.of(10, 0));
        Event tieC = event(club, base, LocalTime.of(10, 0));
        Event earliest = event(club, base, LocalTime.of(8, 0));

        expectedAscending.addAll(List.of(
                earliest.getId(), tieA.getId(), tieB.getId(), tieC.getId(), later.getId()));
    }

    @Test
    void pagesThroughAllEventsInDateOrderWithoutRepeatsOrGaps() throws Exception {
        List<Long> seen = new ArrayList<>();
        for (int page = 0; page < 3; page++) {
            seen.addAll(idsOn("order=DATE_ASC&size=2&page=" + page));
        }
        assertThat(seen).containsExactlyElementsOf(expectedAscending);
    }

    @Test
    void defaultsToSoonestFirst() throws Exception {
        assertThat(idsOn("size=20")).containsExactlyElementsOf(expectedAscending);
    }

    @Test
    void dateDescSortsAcrossPagesNotJustWithinOne() throws Exception {
        // With page-local sorting, page 0 would hold the two *soonest* events
        // reversed; the latest event must come first overall.
        List<Long> seen = new ArrayList<>();
        for (int page = 0; page < 3; page++) {
            seen.addAll(idsOn("order=DATE_DESC&size=2&page=" + page));
        }
        assertThat(seen).containsExactlyElementsOf(expectedAscending.reversed());
    }

    @Test
    void rejectsUnknownOrder() throws Exception {
        mockMvc.perform(get("/api/events").param("order", "MOST_POPULAR")).andExpect(status().isBadRequest());
    }

    @Test
    void ignoresArbitrarySortParameter() throws Exception {
        // Raw Spring Data ?sort= must not let clients sort by unexpected columns.
        assertThat(idsOn("sort=title,desc&size=20")).containsExactlyElementsOf(expectedAscending);
    }

    private List<Long> idsOn(String query) throws Exception {
        String body = mockMvc.perform(get("/api/events?search=" + KEYWORD + "&" + query))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<Number> ids = JsonPath.read(body, "$.content[*].id");
        return ids.stream().map(Number::longValue).toList();
    }

    private Event event(Club club, LocalDate date, LocalTime start) {
        return eventRepository.save(Event.builder()
                .title(KEYWORD + " " + date + " " + start).description("desc")
                .eventDate(date).startTime(start).endTime(start.plusHours(1))
                .location("Hall").capacity(50).category(EventCategory.TECHNICAL).status(EventStatus.APPROVED)
                .organizer(club.getOrganizer()).club(club)
                .build());
    }
}
