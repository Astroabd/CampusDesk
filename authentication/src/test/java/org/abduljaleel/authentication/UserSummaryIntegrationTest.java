package org.abduljaleel.authentication;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;
import org.abduljaleel.authentication.model.Role;
import org.abduljaleel.authentication.model.User;
import org.abduljaleel.authentication.repository.UserRepository;
import org.abduljaleel.authentication.service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.config.location=classpath:application-test.yaml",
        "jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=", "jwt.expiration=900000"})
class UserSummaryIntegrationTest {
    @LocalServerPort int port;
    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtService jwt;
    @Autowired JsonMapper mapper;
    HttpClient client = HttpClient.newHttpClient();
    User learner, otherLearner, support;

    @BeforeEach void setup() {
        // This test only clears the dedicated test database.
        assertEquals("campusdesk_auth_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
        users.deleteAll();
        learner = save("Sam", "Taylor", "names-learner@campusdesk.test", Role.LEARNER);
        otherLearner = save("Robin", "Green", "names-other@campusdesk.test", Role.LEARNER);
        support = save("Alex", "Support", "names-support@campusdesk.test", Role.SUPPORT);
    }

    @Test void supportReadsRequesterNameWithoutPrivateAccountFields() throws Exception {
        var response = get(learner.getId(), support);
        assertEquals(200, response.statusCode(), response.body());
        var json = mapper.readTree(response.body());
        assertEquals(learner.getId().toString(), json.get("id").asString());
        assertEquals("Sam", json.get("firstName").asString());
        assertEquals("Taylor", json.get("lastName").asString());
        assertEquals(3, json.size());
        assertFalse(response.body().contains("password"));
        assertFalse(response.body().contains("email"));
        assertFalse(response.body().contains("role"));
    }

    @Test void learnerCanReadOwnName() throws Exception {
        assertEquals(200, get(learner.getId(), learner).statusCode());
    }

    @Test void learnerCanReadSupportNameForAssignmentAndHistory() throws Exception {
        var response = get(support.getId(), learner);
        assertEquals(200, response.statusCode(), response.body());
        assertEquals("Alex", mapper.readTree(response.body()).get("firstName").asString());
    }

    @Test void learnerCannotReadAnotherLearnerName() throws Exception {
        var response = get(otherLearner.getId(), learner);
        assertEquals(403, response.statusCode(), response.body());
        assertFalse(response.body().contains("Robin"));
        assertFalse(response.body().contains("Green"));
    }

    @Test void anonymousCannotReadNames() throws Exception {
        assertEquals(401, get(learner.getId(), null).statusCode());
    }

    @Test void missingAccountReturnsNotFound() throws Exception {
        var response = get(UUID.randomUUID(), support);
        assertEquals(404, response.statusCode(), response.body());
    }

    @Test void profileChangesAreVisibleOnNextLookup() throws Exception {
        learner.setFirstName("Samuel");
        users.saveAndFlush(learner);
        var response = get(learner.getId(), support);
        assertEquals(200, response.statusCode(), response.body());
        assertEquals("Samuel", mapper.readTree(response.body()).get("firstName").asString());
    }

    private User save(String firstName, String lastName, String email, Role role) {
        User user = new User();
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setEmail(email);
        user.setPassword(encoder.encode("CampusDesk2026!"));
        user.setRole(role);
        return users.saveAndFlush(user);
    }

    private HttpResponse<String> get(UUID id, User caller) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port
                + "/api/v1/auth/users/" + id)).GET();
        if (caller != null) request.header("Authorization", "Bearer " + jwt.generateToken(caller));
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
