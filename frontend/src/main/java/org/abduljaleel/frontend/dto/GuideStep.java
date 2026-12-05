package org.abduljaleel.frontend.dto;

import jakarta.validation.constraints.Max;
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

public class GuideStep {
  @Max(value = 30, message = "A guide allows at most 30 steps")
  private int position;

  @NotBlank(message = "Step heading is required")
  @Size(max = 200, message = "Step heading is too long")
  private String title;

  @NotBlank(message = "Step instructions are required")
  @Size(max = 5000, message = "Step instructions are too long")
  private String instructions;
}
