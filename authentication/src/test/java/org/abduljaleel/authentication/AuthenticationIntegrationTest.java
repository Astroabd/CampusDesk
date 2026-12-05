package org.abduljaleel.authentication;

import org.abduljaleel.authentication.dto.LoginRequest;
import org.abduljaleel.authentication.dto.LoginResponse;
import org.abduljaleel.authentication.dto.RegisterRequest;
import org.abduljaleel.authentication.dto.UserResponse;
import org.abduljaleel.authentication.model.Role;
import org.abduljaleel.authentication.model.User;
import org.abduljaleel.authentication.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;
import tools.jackson.databind.json.JsonMapper;

import javax.sql.DataSource;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.config.location=classpath:application-test.yaml",
                "jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
                "jwt.expiration=900000"
        }
)
class AuthenticationIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private DataSource dataSource;

    private final HttpClient client = HttpClient.newHttpClient();

    private final RegisterRequest registration = new RegisterRequest(
            "Sam", "Taylor", "sam@campusdesk.test", "CampusDesk2026!");

    @BeforeEach
    void clearTestDatabase() throws Exception {
        try (var connection = dataSource.getConnection()) {
            String database = connection.getCatalog();

            System.out.println("TEST DATABASE: " + database);

            assertEquals(
                    "campusdesk_auth_test",
                    database,
                    "Stopping: integration tests must use campusdesk_auth_test"
            );
        }

        userRepository.deleteAll();
    }
    @Test
    void registerCreatesAnAccountInMysql() throws Exception {
        HttpResponse<String> response = post("/register", registration);

        assertEquals(201, response.statusCode(), response.body());

        User saved = userRepository.findByEmail(
                registration.getEmail()).orElseThrow();

        UserResponse body = jsonMapper.readValue(
                response.body(), UserResponse.class);

        assertEquals(saved.getId(), body.getId());
        assertEquals(registration.getEmail(), body.getEmail());
        assertEquals(Role.LEARNER, saved.getRole());
        assertNotEquals(registration.getPassword(), saved.getPassword());

        assertTrue(passwordEncoder.matches(
                registration.getPassword(), saved.getPassword()));

        assertFalse(response.body().contains("password"));
    }

    @Test
    void registerRejectsADuplicateEmail() throws Exception {
        assertEquals(201, post("/register", registration).statusCode());

        HttpResponse<String> response = post("/register", registration);

        assertEquals(409, response.statusCode(), response.body());

        assertTrue(response.body().contains(
                "An account already exists with this email address."));

        assertEquals(1, userRepository.count());
    }

    @Test
    void registerRejectsAnInvalidEmail() throws Exception {
        RegisterRequest invalid = new RegisterRequest(
                "Sam", "Taylor", "invalid-email", "CampusDesk2026!");

        HttpResponse<String> response = post("/register", invalid);

        assertEquals(400, response.statusCode(), response.body());
        assertTrue(response.body().contains("Enter a valid email address"));
        assertEquals(0, userRepository.count());
    }

    @Test
    void loginReturnsATokenThatAllowsAccessToMe() throws Exception {
        assertEquals(201, post("/register", registration).statusCode());

        LoginRequest request = new LoginRequest(
                registration.getEmail(), registration.getPassword());

        HttpResponse<String> login = post("/login", request);

        assertEquals(200, login.statusCode(), login.body());

        LoginResponse token = jsonMapper.readValue(
                login.body(), LoginResponse.class);

        assertNotNull(token.getAccessToken());
        assertEquals("Bearer", token.getTokenType());

        HttpResponse<String> me = getMe(token.getAccessToken());

        assertEquals(200, me.statusCode(), me.body());

        UserResponse profile = jsonMapper.readValue(
                me.body(), UserResponse.class);

        assertEquals(registration.getEmail(), profile.getEmail());
        assertEquals(Role.LEARNER, profile.getRole());
        assertFalse(me.body().contains("password"));
    }

    @Test
    void loginRejectsAnIncorrectPassword() throws Exception {
        assertEquals(201, post("/register", registration).statusCode());

        LoginRequest request = new LoginRequest(
                registration.getEmail(), "WrongPassword2026!");

        HttpResponse<String> response = post("/login", request);

        assertEquals(401, response.statusCode(), response.body());

        assertTrue(response.body().contains(
                "Incorrect email address or password."));

        assertFalse(response.body().contains("accessToken"));
    }

    @Test
    void meRequiresAuthentication() throws Exception {
        HttpResponse<String> response = getMe(null);

        assertEquals(401, response.statusCode(), response.body());
    }

    @Test
    void meRejectsAnInvalidToken() throws Exception {
        HttpResponse<String> response = getMe("invalid-token");

        assertEquals(401, response.statusCode(), response.body());
    }

    private HttpResponse<String> post(String path, Object body)
            throws Exception {

        HttpRequest request = HttpRequest.newBuilder(
                        URI.create(
                                "http://localhost:" + port + "/api/v1/auth" + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        jsonMapper.writeValueAsString(body)))
                .build();

        return client.send(
                request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> getMe(String token) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(
                URI.create("http://localhost:" + port + "/api/v1/auth/me"));

        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }

        return client.send(
                request.GET().build(),
                HttpResponse.BodyHandlers.ofString()
        );
    }
}