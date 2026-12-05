package org.abduljaleel.ticket;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.abduljaleel.ticket.model.*;
import org.abduljaleel.ticket.repository.TicketHistoryRepository;
import org.abduljaleel.ticket.repository.TicketRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.config.location=classpath:application-test.yaml")
@ActiveProfiles("test")
class TicketIntegrationTest {
    @LocalServerPort private int port;
    @Autowired private TicketRepository tickets;
    @Autowired private TicketHistoryRepository history;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JsonMapper mapper;
    @Value("${jwt.secret}") private String secret;

    private final HttpClient client = HttpClient.newHttpClient();
    private final UUID learnerId = UUID.randomUUID();
    private final UUID supportId = UUID.randomUUID();
    private static final String BASE = "/api/v1/tickets";
    private static final String BODY = """
            {"title":"Wi-Fi issue","description":"Cannot connect on campus.","category":"NETWORK"}
            """;

    @BeforeEach
    void cleanOnlyTheDedicatedTestDatabase() {
        assertEquals("campusdesk_tickets_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
        history.deleteAll();
        tickets.deleteAll();
    }

    @Test
    void titleAndUuidSearchPreserveOwnershipAndFilters() throws Exception {
        UUID mine = createTicket(learnerId);
        createTicket(UUID.randomUUID());
        var response = send("GET", BASE + "?q=WI-FI&category=NETWORK", token(learnerId, Role.LEARNER), null);
        assertEquals(200, response.statusCode(), response.body());
        assertEquals(1, json(response).path("totalElements").asInt());
        response = send("GET", BASE + "?q=CD-" + mine.toString().substring(0,8), token(learnerId, Role.LEARNER), null);
        assertEquals(1, json(response).path("totalElements").asInt());
        response = send("GET", BASE + "?q=Wi-Fi&category=HARDWARE", token(learnerId, Role.LEARNER), null);
        assertEquals(0, json(response).path("totalElements").asInt());
        response = send("GET", BASE + "?q=Wi-Fi", token(supportId, Role.SUPPORT), null);
        assertEquals(2, json(response).path("totalElements").asInt());
    }

    @Test
    void wildcardCharactersAreLiteralAndLongSearchIsRejected() throws Exception {
        createTicket(learnerId);
        var response = send("GET", BASE + "?q=%25", token(learnerId, Role.LEARNER), null);
        assertEquals(200, response.statusCode(), response.body());
        assertEquals(0, json(response).path("totalElements").asInt());
        response = send("GET", BASE + "?q=" + "x".repeat(101), token(learnerId, Role.LEARNER), null);
        assertEquals(400, response.statusCode());
    }

    @Test
    void creationPersistsTheTicketAndInitialHistory() throws Exception {
        UUID id = createTicket(learnerId);
        Ticket saved = tickets.findById(id).orElseThrow();
        assertEquals(learnerId, saved.getSubmittedBy());
        assertEquals(TicketStatus.OPEN, saved.getStatus());
        assertNull(saved.getAssignedTo());
        assertNotNull(saved.getCreatedAt());
        assertEquals(0L, saved.getVersion());
        var entries = history.findByTicketIdOrderByOccurredAtAscIdAsc(id);
        assertEquals(1, entries.size());
        assertNull(entries.get(0).getPreviousStatus());
        assertEquals(TicketStatus.OPEN, entries.get(0).getNewStatus());
    }

    @Test
    void missingOrInvalidTokenReturns401() throws Exception {
        assertEquals(401, send("GET", BASE, null, null).statusCode());
        var response = send("GET", BASE, "invalid", null);
        assertEquals(401, response.statusCode());
        assertEquals(401, json(response).path("status").asInt());
    }

    @Test
    void invalidTicketAndUnknownFieldsReturn400() throws Exception {
        String token = token(learnerId, Role.LEARNER);
        var response = send("POST", BASE, token, "{}");
        assertEquals(400, response.statusCode());
        assertFalse(json(response).path("message").asText().isBlank());
        response = send("POST", BASE, token, """
                {"title":"Issue","description":"Help","category":"NETWORK","submittedBy":"fake"}
                """);
        assertEquals(400, response.statusCode());
        assertEquals(0, tickets.count());
    }

    @Test
    void supportCannotCreateAndLearnerCannotTake() throws Exception {
        assertEquals(403, send("POST", BASE, token(supportId, Role.SUPPORT), BODY).statusCode());
        UUID id = createTicket(learnerId);
        assertEquals(403, send("POST", BASE + "/" + id + "/take", token(learnerId, Role.LEARNER),
                "{\"version\":0}").statusCode());
    }

    @Test
    void learnersSeeOnlyTheirTicketsAndSupportSeesAll() throws Exception {
        createTicket(learnerId);
        UUID otherId = createTicket(UUID.randomUUID());
        var response = send("GET", BASE, token(learnerId, Role.LEARNER), null);
        assertEquals(200, response.statusCode());
        assertEquals(1, json(response).path("totalElements").asInt());
        response = send("GET", BASE, token(supportId, Role.SUPPORT), null);
        assertEquals(200, response.statusCode());
        assertEquals(2, json(response).path("totalElements").asInt());
        assertEquals(403, send("GET", BASE + "/" + otherId,
                token(learnerId, Role.LEARNER), null).statusCode());
        assertEquals(403, send("GET", BASE + "/" + otherId + "/history",
                token(learnerId, Role.LEARNER), null).statusCode());
    }

    @Test
    void filtersAndPaginationAreValidated() throws Exception {
        createTicket(learnerId);
        String token = token(learnerId, Role.LEARNER);
        var response = send("GET", BASE + "?status=OPEN&category=NETWORK&size=1", token, null);
        assertEquals(200, response.statusCode());
        assertEquals(1, json(response).path("content").size());
        response = send("GET", BASE + "?status=RESOLVED", token, null);
        assertEquals(200, response.statusCode());
        assertEquals(0, json(response).path("totalElements").asInt());
        assertEquals(400, send("GET", BASE + "?size=500", token, null).statusCode());
        assertEquals(400, send("GET", BASE + "?status=BAD", token, null).statusCode());
    }

    @Test
    void supportCanTakeAndResolveWithThreeHistoryEntries() throws Exception {
        UUID id = createTicket(learnerId);
        String token = token(supportId, Role.SUPPORT);
        var response = send("POST", BASE + "/" + id + "/take", token, "{\"version\":0}");
        assertEquals(200, response.statusCode(), response.body());
        assertEquals("IN_PROGRESS", json(response).path("status").asText());
        assertEquals(supportId.toString(), json(response).path("assignedTo").asText());
        assertEquals(1, json(response).path("version").asInt());
        response = send("POST", BASE + "/" + id + "/resolve", token,
                "{\"resolution\":\"Network settings corrected.\",\"version\":1}");
        assertEquals(200, response.statusCode(), response.body());
        assertEquals("RESOLVED", json(response).path("status").asText());
        assertEquals(2, json(response).path("version").asInt());
        response = send("GET", BASE + "/" + id + "/history", token(learnerId, Role.LEARNER), null);
        assertEquals(200, response.statusCode());
        assertEquals(3, json(response).size());
        assertEquals(supportId.toString(), json(response).get(2).path("performedBy").asText());
        assertEquals(409, send("POST", BASE + "/" + id + "/take", token, "{\"version\":2}").statusCode());
    }

    @Test
    void anotherSupportCannotResolveAndBlankResolutionIsRejected() throws Exception {
        UUID id = createTicket(learnerId);
        String path = BASE + "/" + id;
        String token = token(supportId, Role.SUPPORT);
        assertEquals(200, send("POST", path + "/take", token, "{\"version\":0}").statusCode());
        assertEquals(403, send("POST", path + "/resolve", token(UUID.randomUUID(), Role.SUPPORT),
                "{\"resolution\":\"Fixed\",\"version\":1}").statusCode());
        assertEquals(400, send("POST", path + "/resolve", token,
                "{\"resolution\":\"   \",\"version\":1}").statusCode());
        assertEquals(TicketStatus.IN_PROGRESS, tickets.findById(id).orElseThrow().getStatus());
    }

    @Test
    void ownerCanEditAndDeleteAnOpenTicket() throws Exception {
        UUID id = createTicket(learnerId);
        String token = token(learnerId, Role.LEARNER);
        var response = send("PUT", BASE + "/" + id, token,
                "{\"title\":\"Updated issue\",\"description\":\"Details\",\"category\":\"HARDWARE\",\"version\":0}");
        assertEquals(200, response.statusCode(), response.body());
        assertEquals(1, json(response).path("version").asInt());
        assertEquals(204, send("DELETE", BASE + "/" + id, token, "{\"version\":1}").statusCode());
        assertFalse(tickets.existsById(id));
        assertTrue(history.findByTicketIdOrderByOccurredAtAscIdAsc(id).isEmpty());
    }

    @Test
    void staleVersionReturns409AndPreservesTheTicket() throws Exception {
        UUID id = createTicket(learnerId);
        assertEquals(409, send("POST", BASE + "/" + id + "/take", token(supportId, Role.SUPPORT),
                "{\"version\":9}").statusCode());
        assertEquals(TicketStatus.OPEN, tickets.findById(id).orElseThrow().getStatus());
        assertEquals(1, history.count());
    }

    @Test
    void unknownAndMalformedIdsReturn404And400() throws Exception {
        String token = token(learnerId, Role.LEARNER);
        assertEquals(404, send("GET", BASE + "/" + UUID.randomUUID(), token, null).statusCode());
        assertEquals(400, send("GET", BASE + "/invalid-id", token, null).statusCode());
    }

    @Test
    void historyFailureRollsBackTheTicketChange() throws Exception {
        UUID id = createTicket(learnerId);
        TicketHistory duplicate = new TicketHistory();
        duplicate.setTicket(tickets.findById(id).orElseThrow());
        duplicate.setPerformedBy(supportId);
        duplicate.setOccurredAt(LocalDateTime.now());
        duplicate.setPreviousStatus(TicketStatus.OPEN);
        duplicate.setNewStatus(TicketStatus.IN_PROGRESS);
        history.saveAndFlush(duplicate);
        assertEquals(409, send("POST", BASE + "/" + id + "/take", token(supportId, Role.SUPPORT),
                "{\"version\":0}").statusCode());
        Ticket unchanged = tickets.findById(id).orElseThrow();
        assertEquals(TicketStatus.OPEN, unchanged.getStatus());
        assertNull(unchanged.getAssignedTo());
        assertEquals(0L, unchanged.getVersion());
    }

    @Test
    void healthAndSwaggerAreAvailableWithoutAToken() throws Exception {
        assertEquals(200, send("GET", "/actuator/health", null, null).statusCode());
        assertEquals(200, send("GET", "/v3/api-docs", null, null).statusCode());
        assertEquals(403, send("GET", "/actuator/info", token(learnerId, Role.LEARNER), null).statusCode());
    }

    private UUID createTicket(UUID owner) throws Exception {
        var response = send("POST", BASE, token(owner, Role.LEARNER), BODY);
        assertEquals(201, response.statusCode(), response.body());
        return UUID.fromString(json(response).path("id").asText());
    }

    private HttpResponse<String> send(String method, String path, String token, String body) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .header("Content-Type", "application/json");
        if (token != null) builder.header("Authorization", "Bearer " + token);
        var publisher = body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body);
        return client.send(builder.method(method, publisher).build(), HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode json(HttpResponse<String> response) {
        return mapper.readTree(response.body());
    }

    private String token(UUID id, Role role) {
        return Jwts.builder().subject(id.toString()).claim("email", "test@campusdesk.test")
                .claim("role", role.name()).issuer("campusdesk-auth").audience().add("campusdesk-api").and()
                .expiration(new Date(System.currentTimeMillis() + 60000))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret)), Jwts.SIG.HS256).compact();
    }
}
