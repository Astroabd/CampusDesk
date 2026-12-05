package org.abduljaleel.frontend.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.abduljaleel.frontend.model.Role;

import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor

public class UserResponse  {
  private UUID id;
  private String firstName;
  private String lastName;
  private String email;
  private Role role;
}
