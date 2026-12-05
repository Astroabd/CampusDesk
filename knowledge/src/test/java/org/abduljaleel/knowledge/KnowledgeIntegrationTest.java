package org.abduljaleel.knowledge;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.abduljaleel.knowledge.model.*;
import org.abduljaleel.knowledge.repository.GuideRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.config.location=classpath:application-test.yaml")
@ActiveProfiles("test")
class KnowledgeIntegrationTest {
    @LocalServerPort private int port;
    @Autowired private GuideRepository guides;
    @Autowired private MongoTemplate mongo;
    @Autowired private JsonMapper mapper;
    @Value("${jwt.secret}") private String secret;

    private final HttpClient client = HttpClient.newHttpClient();
    private final UUID supportId = UUID.randomUUID();
    private static final String BASE = "/api/v1/guides";
    private static final String BODY = """
            {"title":"Wi-Fi setup","summary":"Connect to campus Wi-Fi.","category":"NETWORK",
             "steps":[{"title":"Open settings","instructions":"Choose Wi-Fi."},
                      {"title":"Connect","instructions":"Select the campus network."}]}
            """;

    @BeforeEach
    void cleanOnlyTheDedicatedTestDatabase() {
        assertEquals("campusdesk_knowledge_test", mongo.getDb().getName());
        guides.deleteAll();
    }

    @Test
    void creationStoresOneDocumentWithOrderedEmbeddedSteps() throws Exception {
        var response = send("POST", BASE, token(Role.SUPPORT), BODY);
        assertEquals(201, response.statusCode(), response.body());
        JsonNode result = json(response);
        Guide saved = guides.findById(result.path("id").asText()).orElseThrow();
        assertEquals(GuideStatus.DRAFT, saved.getStatus());
        assertEquals(supportId.toString(), saved.getAuthorId());
        assertEquals(0L, saved.getVersion());
        assertEquals(2, saved.getSteps().size());
        assertEquals(1, saved.getSteps().get(0).getPosition());
        assertEquals(2, saved.getSteps().get(1).getPosition());
        assertNotNull(saved.getCreatedAt());
        assertTrue(mongo.getCollection("guides").find().first().get("steps") instanceof List<?>);
    }

    @Test
    void anonymousAndLearnerCannotWriteGuides() throws Exception {
        assertEquals(401, send("POST", BASE, null, BODY).statusCode());
        assertEquals(403, send("POST", BASE, token(Role.LEARNER), BODY).statusCode());
        assertEquals(0, guides.count());
    }

    @Test
    void draftsAreHiddenFromPublicAndLearnersEvenWithAStatusFilter() throws Exception {
        Guide draft = draft("Draft Wi-Fi guide", Category.NETWORK);
        Guide published = publishFixture("Published Wi-Fi guide", Category.NETWORK);
        for (String authorization : new String[]{null, token(Role.LEARNER)}) {
            var list = send("GET", BASE + "?status=DRAFT", authorization, null);
            assertEquals(200, list.statusCode());
            assertEquals(1, json(list).path("totalElements").asLong());
            assertEquals(published.getId(), json(list).path("content").get(0).path("id").asText());
            assertEquals(404, send("GET", BASE + "/" + draft.getId(), authorization, null).statusCode());
            assertEquals(200, send("GET", BASE + "/" + published.getId(), authorization, null).statusCode());
        }
        assertEquals(200, send("GET", BASE + "/" + draft.getId(), token(Role.SUPPORT), null).statusCode());
        assertEquals(2, json(send("GET", BASE, token(Role.SUPPORT), null)).path("totalElements").asLong());
    }

    @Test
    void supportCanEditPublishUnpublishAndDeleteAGuide() throws Exception {
        String authorization = token(Role.SUPPORT);
        Guide guide = draft("Wi-Fi setup", Category.NETWORK);
        String path = BASE + "/" + guide.getId();
        String update = BODY.strip().substring(0, BODY.strip().length() - 1) + ",\"version\":0}";
        var edited = send("PUT", path, authorization, update);
        assertEquals(200, edited.statusCode(), edited.body());
        long version = json(edited).path("version").asLong();
        assertEquals(1L, version);
        var published = send("POST", path + "/publish", authorization, versionBody(version));
        assertEquals(200, published.statusCode(), published.body());
        assertEquals("PUBLISHED", json(published).path("status").asText());
        assertEquals(200, send("GET", path, null, null).statusCode());
        version = json(published).path("version").asLong();
        var unpublished = send("POST", path + "/unpublish", authorization, versionBody(version));
        assertEquals(200, unpublished.statusCode());
        assertEquals(404, send("GET", path, null, null).statusCode());
        version = json(unpublished).path("version").asLong();
        assertEquals(204, send("DELETE", path, authorization, versionBody(version)).statusCode());
        assertFalse(guides.existsById(guide.getId()));
    }

    @Test
    void staleVersionReturns409WithoutChangingTheGuide() throws Exception {
        Guide guide = publishFixture("Wi-Fi setup", Category.NETWORK);
        var response = send("POST", BASE + "/" + guide.getId() + "/unpublish",
                token(Role.SUPPORT), versionBody(guide.getVersion() - 1));
        assertEquals(409, response.statusCode());
        assertEquals(GuideStatus.PUBLISHED, guides.findById(guide.getId()).orElseThrow().getStatus());
    }

    @Test
    void publishedGuideCannotBeEditedDeletedOrPublishedAgain() throws Exception {
        Guide guide = publishFixture("Wi-Fi setup", Category.NETWORK);
        String path = BASE + "/" + guide.getId();
        String authorization = token(Role.SUPPORT);
        String update = BODY.strip().substring(0, BODY.strip().length() - 1)
                + ",\"version\":" + guide.getVersion() + "}";
        assertEquals(409, send("PUT", path, authorization, update).statusCode());
        assertEquals(409, send("DELETE", path, authorization, versionBody(guide.getVersion())).statusCode());
        assertEquals(409, send("POST", path + "/publish", authorization, versionBody(guide.getVersion())).statusCode());
    }

    @Test
    void searchFiltersAndPaginationReturnMatchingGuides() throws Exception {
        publishFixture("Wi-Fi setup", Category.NETWORK);
        publishFixture("Wi-Fi troubleshooting", Category.NETWORK);
        publishFixture("Keyboard setup", Category.HARDWARE);
        draft("Hidden Wi-Fi", Category.NETWORK);
        var response = send("GET", BASE + "?q=WI-FI&category=NETWORK&size=1&page=1", null, null);
        assertEquals(200, response.statusCode());
        assertEquals(2, json(response).path("totalElements").asLong());
        assertEquals(2, json(response).path("totalPages").asInt());
        assertEquals(1, json(response).path("content").size());
        assertEquals(1, json(send("GET", BASE + "?status=DRAFT", token(Role.SUPPORT), null))
                .path("totalElements").asLong());
        assertEquals(0, json(send("GET", BASE + "?q=.*", null, null)).path("totalElements").asLong());
    }

    @Test
    void invalidContentStepsAndUnknownFieldsAreRejected() throws Exception {
        String authorization = token(Role.SUPPORT);
        assertEquals(400, send("POST", BASE, authorization, "{}").statusCode());
        assertEquals(400, send("POST", BASE, authorization, BODY.replace("Open settings", " ")).statusCode());
        assertEquals(400, send("POST", BASE, authorization,
                BODY.replace("\"title\":\"Wi-Fi setup\"", "\"status\":\"PUBLISHED\",\"title\":\"Wi-Fi setup\"")).statusCode());
        assertEquals(400, send("POST", BASE, authorization, BODY.replace("NETWORK", "UNKNOWN")).statusCode());
        assertEquals(0, guides.count());
    }

    @Test
    void invalidParametersAndMissingGuidesReturn400And404() throws Exception {
        assertEquals(400, send("GET", BASE + "?page=-1", null, null).statusCode());
        assertEquals(400, send("GET", BASE + "?size=101", null, null).statusCode());
        assertEquals(400, send("GET", BASE + "?category=INVALID", null, null).statusCode());
        assertEquals(400, send("GET", BASE + "/invalid-id", null, null).statusCode());
        assertEquals(404, send("GET", BASE + "/" + UUID.randomUUID(), null, null).statusCode());
    }

    @Test
    void invalidTokenIsRejectedAndDocumentationIsPublic() throws Exception {
        assertEquals(401, send("POST", BASE, "invalid-token", BODY).statusCode());
        assertEquals(401, send("GET", BASE, "invalid-token", null).statusCode());
        assertEquals(200, send("GET", "/actuator/health", null, null).statusCode());
        var docs = send("GET", "/v3/api-docs", null, null);
        assertEquals(200, docs.statusCode(), docs.body());
        assertTrue(json(docs).path("paths").has(BASE));
        assertTrue(json(docs).path("components").path("securitySchemes").has("bearerAuth"));
        JsonNode security = json(docs).path("paths").path(BASE).path("get").path("security");
        assertEquals(2, security.size());
        assertTrue(security.get(0).has("bearerAuth"));
        assertEquals(0, security.get(1).size());
        assertEquals(200, send("GET", "/swagger-ui/index.html", null, null).statusCode());
    }

    private Guide draft(String title, Category category) {
        Guide guide = new Guide();
        guide.setId(UUID.randomUUID().toString());
        guide.setAuthorId(supportId.toString());
        guide.setTitle(title);
        guide.setSummary("Connect to campus Wi-Fi.");
        guide.setCategory(category);
        guide.setStatus(GuideStatus.DRAFT);
        guide.setCreatedAt(Instant.now());
        guide.setUpdatedAt(Instant.now());
        guide.setSteps(List.of(new GuideStep(1, "Open settings", "Choose Wi-Fi.")));
        return guides.save(guide);
    }

    private Guide publishFixture(String title, Category category) {
        Guide guide = draft(title, category);
        guide.setStatus(GuideStatus.PUBLISHED);
        return guides.save(guide);
    }

    private String token(Role role) {
        return Jwts.builder().subject(supportId.toString()).claim("email", "user@campusdesk.test")
                .claim("role", role.name()).issuer("campusdesk-auth").audience().add("campusdesk-api").and()
                .expiration(new Date(System.currentTimeMillis() + 600000))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret)), Jwts.SIG.HS256).compact();
    }

    private HttpResponse<String> send(String method, String path, String token, String body) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json");
        if (token != null) builder.header("Authorization", "Bearer " + token);
        builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body));
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode json(HttpResponse<String> response) {
        return mapper.readTree(response.body());
    }

    private String versionBody(long version) {
        return "{\"version\":" + version + "}";
    }
}
