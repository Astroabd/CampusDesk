package org.abduljaleel.frontend.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class VersionRequest  {
  @NotNull(message = "Record version is required")
  @PositiveOrZero(message = "Version must be positive or zero")
  private Long version;
}
