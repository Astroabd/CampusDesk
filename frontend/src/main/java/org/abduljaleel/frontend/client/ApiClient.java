package org.abduljaleel.frontend.client;

import java.util.*;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.abduljaleel.frontend.security.FrontUser;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class ApiClient {
  private final RestClient apiRestClient;
  private final ObjectMapper mapper;

  public <T> T get(String path, Class<T> type, FrontUser user) {
    return execute(() -> request(HttpMethod.GET, path, user).retrieve().body(type));
  }

  public <T> T get(String path, ParameterizedTypeReference<T> type, FrontUser user) {
    return execute(() -> request(HttpMethod.GET, path, user).retrieve().body(type));
  }

  public <T> T send(HttpMethod method, String path, Object body, Class<T> type, FrontUser user) {
    return execute(() -> request(method, path, user).body(body).retrieve().body(type));
  }

  private RestClient.RequestBodySpec request(HttpMethod method, String path, FrontUser user) {
    var request = apiRestClient.method(method).uri(java.net.URI.create(path));
    if (user != null) request.headers(h -> h.setBearerAuth(user.getToken()));
    return request;
  }

  private <T> T execute(Supplier<T> call) {
    try {
      return call.get();
    } catch (RestClientResponseException e) {
      int status = e.getStatusCode().value();
      if (status >= 500)
        throw new ApiFailure(
            503, "This service is temporarily unavailable. Please try again.", Map.of());
      String message = "The request could not be completed.";
      try {
        var body = mapper.readTree(e.getResponseBodyAsString());
        if (body.hasNonNull("message")) message = body.get("message").asString();
      } catch (Exception ignored) {
        // A gateway can return an empty or non-JSON error body.
      }
      throw new ApiFailure(status, message, Map.of());
    } catch (RestClientException e) {
      throw new ApiFailure(
          503, "This service is temporarily unavailable. Please try again.", Map.of(), e);
    }
  }
}
