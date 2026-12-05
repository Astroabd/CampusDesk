package org.abduljaleel.authentication;

import org.abduljaleel.authentication.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.config.location=classpath:application-test.yaml",
        "jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=", "jwt.expiration=900000"})
class ProfileIntegrationTest {
    @LocalServerPort int port;
    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper mapper;
    HttpClient client = HttpClient.newHttpClient();
    String token;

    @BeforeEach
    void setup() throws Exception {
        assertEquals("campusdesk_auth_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
        users.deleteAll();
        assertEquals(201, send("POST", "/register", Map.of("firstName", "Sam", "lastName", "Taylor",
                "email", "profile@campusdesk.test", "password", "CampusDesk2026!"), false).statusCode());
        var login = send("POST", "/login", Map.of("email", "profile@campusdesk.test", "password", "CampusDesk2026!"), false);
        token = mapper.readTree(login.body()).get("accessToken").asString();
    }

    @Test void savesNamesWithoutChangingEmailRoleOrPassword() throws Exception {
        String hash = users.findByEmail("profile@campusdesk.test").orElseThrow().getPassword();
        var response = send("PUT", "/me", Map.of("firstName", " Samuel ", "lastName", " Green "), true);
        assertEquals(200, response.statusCode(), response.body());
        var saved = users.findByEmail("profile@campusdesk.test").orElseThrow();
        assertEquals("Samuel", saved.getFirstName()); assertEquals("Green", saved.getLastName());
        assertEquals("LEARNER", saved.getRole().name()); assertEquals(hash, saved.getPassword());
        assertFalse(response.body().contains("password"));
    }
    @Test void rejectsInvalidNamesAndUnexpectedRoleField() throws Exception {
        assertEquals(400, send("PUT", "/me", Map.of("firstName", " ", "lastName", "Taylor"), true).statusCode());
        assertEquals(400, send("PUT", "/me", Map.of("firstName", "Sam", "lastName", "Taylor", "role", "SUPPORT"), true).statusCode());
    }
    @Test void anonymousCannotUpdateProfile() throws Exception {
        assertEquals(401, send("PUT", "/me", Map.of("firstName", "Sam", "lastName", "Green"), false).statusCode());
    }
    HttpResponse<String> send(String method, String path, Object body, boolean auth) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/auth" + path))
                .header("Content-Type", "application/json");
        if(auth) request.header("Authorization", "Bearer " + token);
        return client.send(request.method(method, HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body))).build(), HttpResponse.BodyHandlers.ofString());
    }
}
