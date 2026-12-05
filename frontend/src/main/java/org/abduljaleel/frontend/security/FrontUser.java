package org.abduljaleel.frontend.security;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import org.abduljaleel.frontend.dto.UserResponse;
import org.abduljaleel.frontend.model.Role;

import java.time.Instant;
import java.util.UUID;

@Getter
@AllArgsConstructor
public class FrontUser  {
  @Setter private UserResponse user;
  private final String token;
  private final Instant expiresAt;

  public UUID getId() {
    return user.getId();
  }

  public String getName() {
    return user.getFirstName() + " " + user.getLastName();
  }

  public boolean isSupport() {
    return user.getRole() == Role.SUPPORT;
  }
}
