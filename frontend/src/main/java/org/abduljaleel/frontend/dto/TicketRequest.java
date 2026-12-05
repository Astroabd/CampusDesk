package org.abduljaleel.frontend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.abduljaleel.frontend.model.Category;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TicketRequest {
  @NotBlank(message = "Ticket title is required")
  @Size(max = 200, message = "Title must contain at most 200 characters")
  private String title;

  @NotBlank(message = "Describe the problem")
  @Size(max = 10000, message = "Description must contain at most 10000 characters")
  private String description;

  @NotNull(message = "Choose a category")
  private Category category;

  @PositiveOrZero(message = "Version must be positive or zero")
  private Long version;
}
