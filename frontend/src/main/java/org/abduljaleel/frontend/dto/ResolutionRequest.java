package org.abduljaleel.frontend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ResolutionRequest  {
  @NotBlank(message = "A solution is required to resolve this ticket")
  @Size(max = 10000, message = "Solution must contain at most 10000 characters")
  private String resolution;

  @NotNull(message = "Record version is required")
  @PositiveOrZero(message = "Version must be positive or zero")
  private Long version;
}
