package org.abduljaleel.ticket;

import com.sun.net.httpserver.HttpServer;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.abduljaleel.ticket.model.Role;
import org.abduljaleel.ticket.repository.TicketHistoryRepository;
import org.abduljaleel.ticket.repository.TicketRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.config.location=classpath:application-test.yaml",
                "spring.cloud.openfeign.client.config.knowledge.connectTimeout=500",
                "spring.cloud.openfeign.client.config.knowledge.readTimeout=800"
        })
@ActiveProfiles("test")
class TicketSuggestionsIntegrationTest {
    @LocalServerPort private int port;
    @Autowired private TicketRepository tickets;
    @Autowired private TicketHistoryRepository history;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JsonMapper mapper;
    @Value("${jwt.secret}") private String secret;

    private final HttpClient client = HttpClient.newHttpClient();
    private final UUID learnerId = UUID.randomUUID();
    private static final String BASE = "/api/v1/tickets";
    private static final String BODY = """
            {"title":"Wi-Fi issue","description":"Cannot connect on campus.","category":"NETWORK"}
            """;

    // A small JDK HTTP server stands in for Knowledge. Feign itself is real.
    private static final AtomicInteger knowledgeCalls = new AtomicInteger();
    private static volatile int knowledgeStatus = 200;
    private static volatile long knowledgeDelay;
    private static volatile String knowledgeBody = guidePage("NETWORK");
    private static volatile String lastQuery;
    private static volatile String forwardedAuthorization;
    private static final HttpServer knowledgeServer = startKnowledgeServer();

    @DynamicPropertySource
    static void knowledgeAddress(DynamicPropertyRegistry registry) {
        registry.add("spring.cloud.openfeign.client.config.knowledge.url",
                () -> "http://127.0.0.1:" + knowledgeServer.getAddress().getPort());
    }

    @BeforeEach
    void cleanOnlyTheDedicatedTestDatabase() {
        assertEquals("campusdesk_tickets_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
        history.deleteAll();
        tickets.deleteAll();
        knowledgeCalls.set(0);
        knowledgeStatus = 200;
        knowledgeDelay = 0;
        knowledgeBody = guidePage("NETWORK");
        lastQuery = null;
        forwardedAuthorization = null;
    }

    @AfterAll
    static void stopKnowledgeServer() {
        knowledgeServer.stop(0);
    }

    @Test
    void ownerAndSupportReceivePublishedSuggestionsThroughRealFeign() throws Exception {
        UUID id = createTicket(learnerId, BODY);
        var response = send("GET", BASE + "/" + id + "/suggestions", token(learnerId, Role.LEARNER), null);
        assertEquals(200, response.statusCode(), response.body());
        assertEquals(1, json(response).size());
        assertEquals("Wi-Fi guide", json(response).get(0).path("title").asText());
        assertEquals("NETWORK", json(response).get(0).path("category").asText());
        assertTrue(lastQuery.contains("category=NETWORK"));
        assertTrue(lastQuery.contains("status=PUBLISHED"));
        assertTrue(lastQuery.contains("page=0"));
        assertTrue(lastQuery.contains("size=5"));
        assertNull(forwardedAuthorization);
        response = send("GET", BASE + "/" + id + "/suggestions", token(UUID.randomUUID(), Role.SUPPORT), null);
        assertEquals(200, response.statusCode());
        assertEquals(1, json(response).size());
        assertNull(forwardedAuthorization);
        assertEquals(2, knowledgeCalls.get());
    }

    @Test
    void categoryComesFromTheTicketAndNotAQueryParameter() throws Exception {
        UUID id = createTicket(learnerId, BODY.replace("NETWORK", "HARDWARE"));
        knowledgeBody = guidePage("HARDWARE");
        var response = send("GET", BASE + "/" + id + "/suggestions?category=NETWORK",
                token(learnerId, Role.LEARNER), null);
        assertEquals(200, response.statusCode(), response.body());
        assertEquals("HARDWARE", json(response).get(0).path("category").asText());
        assertTrue(lastQuery.contains("category=HARDWARE"));
    }

    @Test
    void forbiddenAndMissingTicketsDoNotContactKnowledge() throws Exception {
        UUID id = createTicket(UUID.randomUUID(), BODY);
        String authorization = token(learnerId, Role.LEARNER);
        assertEquals(403, send("GET", BASE + "/" + id + "/suggestions", authorization, null).statusCode());
        assertEquals(404, send("GET", BASE + "/" + UUID.randomUUID() + "/suggestions", authorization, null).statusCode());
        assertEquals(0, knowledgeCalls.get());
    }

    @Test
    void suggestionsRequireAuthentication() throws Exception {
        UUID id = createTicket(learnerId, BODY);
        assertEquals(401, send("GET", BASE + "/" + id + "/suggestions", null, null).statusCode());
        assertEquals(401, send("GET", BASE + "/" + id + "/suggestions", "invalid-token", null).statusCode());
        assertEquals(0, knowledgeCalls.get());
    }

    @Test
    void knowledge503ReturnsEmptySuggestionsWhileTicketsStillWork() throws Exception {
        UUID id = createTicket(learnerId, BODY);
        knowledgeStatus = 503;
        knowledgeBody = "{\"message\":\"Knowledge unavailable\"}";
        String authorization = token(learnerId, Role.LEARNER);
        var response = send("GET", BASE + "/" + id + "/suggestions", authorization, null);
        assertEquals(200, response.statusCode(), response.body());
        assertTrue(json(response).isArray());
        assertEquals(0, json(response).size());
        assertEquals(200, send("GET", BASE + "/" + id, authorization, null).statusCode());
        createTicket(learnerId, BODY);
        assertEquals(2, tickets.count());
        assertEquals(2, history.count());
        assertEquals(1, knowledgeCalls.get());
    }

    @Test
    void closedKnowledgeConnectionReturnsAnEmptyList() throws Exception {
        UUID id = createTicket(learnerId, BODY);
        knowledgeStatus = 0;
        var response = send("GET", BASE + "/" + id + "/suggestions", token(learnerId, Role.LEARNER), null);
        assertEquals(200, response.statusCode(), response.body());
        assertEquals(0, json(response).size());
        assertTrue(tickets.existsById(id));
    }

    @Test
    void slowKnowledgeResponseIsBoundedByTheReadTimeout() throws Exception {
        UUID id = createTicket(learnerId, BODY);
        knowledgeDelay = 2000;
        long started = System.nanoTime();
        var response = send("GET", BASE + "/" + id + "/suggestions", token(learnerId, Role.LEARNER), null);
        long elapsedMillis = (System.nanoTime() - started) / 1_000_000;
        assertEquals(200, response.statusCode(), response.body());
        assertEquals(0, json(response).size());
        assertTrue(elapsedMillis < 5000, "Suggestions should not wait indefinitely for Knowledge.");
        assertTrue(tickets.existsById(id));
    }

    private static HttpServer startKnowledgeServer() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.setExecutor(Executors.newCachedThreadPool(task -> {
                Thread thread = new Thread(task);
                thread.setDaemon(true);
                return thread;
            }));
            server.createContext("/api/v1/guides", exchange -> {
                knowledgeCalls.incrementAndGet();
                lastQuery = exchange.getRequestURI().getRawQuery();
                forwardedAuthorization = exchange.getRequestHeaders().getFirst("Authorization");
                int status = knowledgeStatus;
                String body = knowledgeBody;
                long delay = knowledgeDelay;
                try {
                    if (delay > 0) Thread.sleep(delay);
                    if (status > 0) {
                        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                        exchange.getResponseHeaders().set("Content-Type", "application/json");
                        exchange.sendResponseHeaders(status, bytes.length);
                        exchange.getResponseBody().write(bytes);
                    }
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                } catch (IOException exception) {
                    // A timed-out HTTP client may close its connection before the reply.
                } finally {
                    exchange.close();
                }
            });
            server.start();
            return server;
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static String guidePage(String category) {
        return """
                {"content":[{"id":"11111111-1111-4111-8111-111111111111","title":"Wi-Fi guide",
                "summary":"Connection instructions.","category":"%s","status":"PUBLISHED",
                "authorId":"22222222-2222-4222-8222-222222222222","steps":[],
                "createdAt":"2026-11-20T00:00:00Z","updatedAt":"2026-11-20T00:00:00Z","version":1}],
                "page":0,"size":5,"totalElements":1,"totalPages":1}
                """.formatted(category);
    }

    private UUID createTicket(UUID owner, String body) throws Exception {
        var response = send("POST", BASE, token(owner, Role.LEARNER), body);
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
        return Jwts.builder().subject(id.toString()).claim("email", "test@campusdesk.test").claim("role", role.name())
                .issuer("campusdesk-auth").audience().add("campusdesk-api").and()
                .expiration(new Date(System.currentTimeMillis() + 600000))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret)), Jwts.SIG.HS256).compact();
    }
}