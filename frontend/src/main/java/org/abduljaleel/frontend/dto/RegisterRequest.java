package org.abduljaleel.frontend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class RegisterRequest {
  @NotBlank(message = "First name is required")
  @Size(max = 100, message = "First name must contain at most 100 characters")
  private String firstName;

  @NotBlank(message = "Last name is required")
  @Size(max = 100, message = "Last name must contain at most 100 characters")
  private String lastName;

  @NotBlank(message = "Email is required")
  @Email(message = "Enter a valid email address")
  @Size(max = 254, message = "Email is too long")
  private String email;

  @NotBlank(message = "Password is required")
  @Size(min = 12, max = 72, message = "Password must contain 12 to 72 characters")
  private String password;
}
