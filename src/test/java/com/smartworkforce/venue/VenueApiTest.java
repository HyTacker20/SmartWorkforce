package com.smartworkforce.venue;

import com.smartworkforce.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class VenueApiTest {

    private static final ZoneId KYIV = ZoneId.of("Europe/Kyiv");

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private VenueRepository venueRepository;

    @BeforeEach
    void clearVenues() {
        venueRepository.deleteAll();
    }

    @Test
    void createsVenueAndPointsToIt() {
        MvcTestResult result = post("""
                {"name": "Central", "address": "Main St 1", "timeZone": "Europe/Kyiv"}""");

        Long id = venueRepository.findAll().getFirst().getId();
        assertThat(result).hasStatus(201)
                .hasHeader("Location", "http://localhost/api/venues/" + id);
        assertThat(result).bodyJson().isLenientlyEqualTo("""
                {"id": %d, "name": "Central", "address": "Main St 1", "timeZone": "Europe/Kyiv"}""".formatted(id));
        assertThat(result).bodyJson().extractingPath("$.createdAt").isNotNull();
    }

    @Test
    void stripsSpacesAroundName() {
        assertThat(post("""
                {"name": "  Central  ", "timeZone": "Europe/Kyiv"}"""))
                .hasStatus(201)
                .bodyJson().extractingPath("$.name").isEqualTo("Central");
    }

    @Test
    void listsVenuesSortedByName() {
        save("Riverside");
        save("Airport");

        assertThat(mvc.get().uri("/api/venues")).hasStatusOk()
                .bodyJson().extractingPath("$[*].name").asArray().containsExactly("Airport", "Riverside");
    }

    @Test
    void returnsVenueById() {
        Long id = save("Central");

        assertThat(mvc.get().uri("/api/venues/{id}", id)).hasStatusOk()
                .bodyJson().extractingPath("$.name").isEqualTo("Central");
    }

    @Test
    void updatesVenue() {
        Long id = save("Central");

        assertThat(put(id, """
                {"name": "Downtown", "address": "New St 2", "timeZone": "Europe/Warsaw"}"""))
                .hasStatusOk();

        assertThat(mvc.get().uri("/api/venues/{id}", id)).bodyJson().isLenientlyEqualTo("""
                {"name": "Downtown", "address": "New St 2", "timeZone": "Europe/Warsaw"}""");
    }

    @Test
    void keepsOwnNameOnUpdate() {
        Long id = save("Central");

        assertThat(put(id, """
                {"name": "Central", "timeZone": "Europe/Warsaw"}""")).hasStatusOk();
    }

    @Test
    void deletesVenue() {
        Long id = save("Central");

        assertThat(mvc.delete().uri("/api/venues/{id}", id)).hasStatus(204);
        assertThat(venueRepository.existsById(id)).isFalse();
    }

    @Test
    void returns404ForUnknownVenue() {
        String body = """
                {"name": "Central", "timeZone": "Europe/Kyiv"}""";

        assertThat(mvc.get().uri("/api/venues/{id}", 0)).hasStatus(404);
        assertThat(put(0L, body)).hasStatus(404);
        assertThat(mvc.delete().uri("/api/venues/{id}", 0)).hasStatus(404);
    }

    @Test
    void rejectsDuplicateNameOnCreate() {
        save("Central");

        assertThat(post("""
                {"name": "Central", "timeZone": "Europe/Kyiv"}""")).hasStatus(409);
        assertThat(venueRepository.count()).isEqualTo(1);
    }

    @Test
    void rejectsDuplicateNameOnUpdate() {
        save("Central");
        Long id = save("Airport");

        assertThat(put(id, """
                {"name": "Central", "timeZone": "Europe/Kyiv"}""")).hasStatus(409);
    }

    @Test
    void reportsEveryInvalidField() {
        MvcTestResult result = post("""
                {"name": " ", "address": "%s", "timeZone": ""}""".formatted("a".repeat(301)));

        assertThat(result).hasStatus(400)
                .bodyJson().extractingPath("$.errors").asMap()
                .containsOnlyKeys("name", "address", "timeZone");
    }

    @Test
    void reportsUnknownTimeZoneOnItsField() {
        assertThat(post("""
                {"name": "Central", "timeZone": "Europe/Atlantis"}"""))
                .hasStatus(400)
                .bodyJson().extractingPath("$.errors").asMap().containsOnlyKeys("timeZone");
    }

    @Test
    void storesBlankAddressAsNull() {
        assertThat(post("""
                {"name": "Central", "address": "  ", "timeZone": "Europe/Kyiv"}"""))
                .hasStatus(201)
                .bodyJson().extractingPath("$.address").isNull();
    }

    @Test
    void answers409WhenSameNameIsCreatedConcurrently() throws Exception {
        int requests = 8;
        CountDownLatch start = new CountDownLatch(1);
        List<Integer> statuses = new ArrayList<>();

        try (ExecutorService pool = Executors.newFixedThreadPool(requests)) {
            List<Future<Integer>> results = new ArrayList<>();
            for (int i = 0; i < requests; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    return post("""
                            {"name": "Central", "timeZone": "Europe/Kyiv"}""").getResponse().getStatus();
                }));
            }
            start.countDown();
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
        }

        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
    }

    @Test
    void answers409WhenVenuesAreRenamedToSameNameConcurrently() throws Exception {
        List<Long> ids = List.of(save("A"), save("B"), save("C"), save("D"), save("E"), save("F"));
        CountDownLatch start = new CountDownLatch(1);
        List<Integer> statuses = new ArrayList<>();

        try (ExecutorService pool = Executors.newFixedThreadPool(ids.size())) {
            List<Future<Integer>> results = new ArrayList<>();
            for (Long id : ids) {
                results.add(pool.submit(() -> {
                    start.await();
                    return put(id, """
                            {"name": "Central", "timeZone": "Europe/Kyiv"}""").getResponse().getStatus();
                }));
            }
            start.countDown();
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
        }

        assertThat(statuses).containsOnly(200, 409).containsOnlyOnce(200);
    }

    @Test
    void describesRequiredAndNullableFieldsInOpenApi() {
        MvcTestResult docs = mvc.get().uri("/v3/api-docs").exchange();

        assertThat(docs).hasStatusOk();
        assertThat(docs).bodyJson().extractingPath("$.components.schemas.VenueResponse.required").asArray()
                .containsExactlyInAnyOrder("id", "name", "address", "timeZone", "createdAt");
        assertThat(docs).bodyJson().extractingPath("$.components.schemas.VenueResponse.properties.address.type").asArray()
                .containsExactlyInAnyOrder("string", "null");
        assertThat(docs).bodyJson().extractingPath("$.components.schemas.VenueRequest.properties.address.type").asArray()
                .containsExactlyInAnyOrder("string", "null");
    }

    private Long save(String name) {
        return venueRepository.save(new Venue(name, null, KYIV)).getId();
    }

    private MvcTestResult post(String body) {
        return mvc.post().uri("/api/venues").contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }

    private MvcTestResult put(Long id, String body) {
        return mvc.put().uri("/api/venues/{id}", id).contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }
}
