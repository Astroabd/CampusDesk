package org.abduljaleel.frontend;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import java.io.IOException;
import java.time.Instant;
import java.util.*;
import org.abduljaleel.frontend.client.*;
import org.abduljaleel.frontend.security.FrontUser;
import org.abduljaleel.frontend.dto.*;
import org.abduljaleel.frontend.model.Role;
import org.junit.jupiter.api.*;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

class ApiClientTest {
  RestClient.Builder builder = RestClient.builder().baseUrl("http://gateway");
  MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
  ApiClient api = new ApiClient(builder.build(), JsonMapper.builder().build());

  @AfterEach
  void verify() {
    server.verify();
  }

  @Test
  void successDeserializesSafeUser() {
    server
        .expect(requestTo("http://gateway/user"))
        .andRespond(withSuccess("{\"firstName\":\"Sam\"}", MediaType.APPLICATION_JSON));
    assertEquals("Sam", api.get("/user", UserResponse.class, null).getFirstName());
  }

  @Test
  void tokenIsSentInBearerHeader() {
    FrontUser user =
        new FrontUser(
            new UserResponse(UUID.randomUUID(), "A", "B", "e@x.test", Role.LEARNER),
            "token",
            Instant.now().plusSeconds(60));
    server
        .expect(requestTo("http://gateway/user"))
        .andExpect(header("Authorization", "Bearer token"))
        .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
    api.get("/user", UserResponse.class, user);
  }

  @Test
  void serverFailureBecomesUnavailable() {
    server.expect(requestTo("http://gateway/user")).andRespond(withServerError());
    assertEquals(
        503,
        assertThrows(ApiFailure.class, () -> api.get("/user", UserResponse.class, null))
            .getStatus());
  }

  @Test
  void networkFailureBecomesUnavailable() {
    server
        .expect(requestTo("http://gateway/user"))
        .andRespond(withException(new IOException("Connection refused")));
    assertEquals(
        503,
        assertThrows(ApiFailure.class, () -> api.get("/user", UserResponse.class, null))
            .getStatus());
  }

  @Test
  void controlledErrorRetainsMessageAndFields() {
    server
        .expect(requestTo("http://gateway/user"))
        .andRespond(
            withStatus(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body(
                    "{\"status\":400,\"message\":\"Check"
                        + " fields\",\"fieldErrors\":{\"email\":\"Invalid email\"}}"));
    var e = assertThrows(ApiFailure.class, () -> api.get("/user", UserResponse.class, null));
    assertEquals("Check fields", e.getMessage());
    assertTrue(e.getFieldErrors().isEmpty());
  }

  @Test
  void unknownErrorBodyGetsSafeFallback() {
    server
        .expect(requestTo("http://gateway/user"))
        .andRespond(withStatus(HttpStatus.BAD_REQUEST).body("not-json"));
    assertEquals(
        400,
        assertThrows(ApiFailure.class, () -> api.get("/user", UserResponse.class, null))
            .getStatus());
  }

  @Test
  void emptyErrorMessageGetsSafeFallback() {
    server
        .expect(requestTo("http://gateway/user"))
        .andRespond(
            withStatus(HttpStatus.UNAUTHORIZED).contentType(MediaType.APPLICATION_JSON).body("{}"));
    assertEquals(
        "The request could not be completed.",
        assertThrows(ApiFailure.class, () -> api.get("/user", UserResponse.class, null))
            .getMessage());
  }

  @Test
  void typedPagesRetainElementTypes() {
    server
        .expect(requestTo("http://gateway/guides"))
        .andRespond(
            withSuccess(
                "{\"content\":[{\"title\":\"Wi-Fi\"}],\"page\":0,\"size\":10,\"totalElements\":1,\"totalPages\":1}",
                MediaType.APPLICATION_JSON));
    var page =
        api.get("/guides", new ParameterizedTypeReference<PageResponse<GuideResponse>>() {}, null);
    assertEquals("Wi-Fi", page.getContent().get(0).getTitle());
  }

  @Test
  void sendUsesRequestedMethodAndBody() {
    server
        .expect(requestTo("http://gateway/delete"))
        .andExpect(method(HttpMethod.DELETE))
        .andExpect(content().json("{\"version\":0}"))
        .andRespond(withNoContent());
    api.send(HttpMethod.DELETE, "/delete", new VersionRequest(0L), Void.class, null);
  }
}
