package org.abduljaleel.frontend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.abduljaleel.frontend.model.Category;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class GuideRequest  {
  @NotBlank(message = "Guide title is required")
  @Size(max = 300, message = "Guide title is too long")
  private String title;

  @NotBlank(message = "Guide summary is required")
  @Size(max = 3000, message = "Guide summary is too long")
  private String summary;

  @NotNull(message = "Choose a category")
  private Category category;

  @NotNull(message = "Guide steps are required")
  @Size(min = 1, max = 30, message = "A guide requires 1 to 30 steps")
  private List<@NotNull(message = "Guide steps cannot contain an empty item") @Valid GuideStep>
      steps;

  @PositiveOrZero(message = "Version must be positive or zero")
  private Long version;
}
