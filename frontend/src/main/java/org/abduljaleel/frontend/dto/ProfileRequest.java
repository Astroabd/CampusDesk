package org.abduljaleel.frontend.dto;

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
public class ProfileRequest {
  @NotBlank(message = "First name is required")
  @Size(max = 100, message = "First name is too long")
  private String firstName;

  @NotBlank(message = "Last name is required")
  @Size(max = 100, message = "Last name is too long")
  private String lastName;
}
