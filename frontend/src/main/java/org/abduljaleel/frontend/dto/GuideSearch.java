package org.abduljaleel.frontend.dto;

import jakarta.validation.constraints.*;
import lombok.*;
import org.abduljaleel.frontend.model.*;

@Getter
@Setter
@NoArgsConstructor
public class GuideSearch {
  @Min(value = 0, message = "Page must not be negative")
  private int page;

  @Min(value = 1, message = "Page size must be at least 1")
  @Max(value = 50, message = "Page size must not exceed 50")
  private int size = 10;

  @Size(max = 100, message = "Search text is too long")
  private String q;

  private Category category;
  private boolean management;
  private GuideStatus status;
}
