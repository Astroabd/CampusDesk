package org.abduljaleel.frontend.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.abduljaleel.frontend.model.Category;
import org.abduljaleel.frontend.model.GuideStatus;

import java.time.Instant;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor

public class GuideResponse {
  private String id;
  private String authorId;
  private String title;
  private String summary;
  private Category category;
  private GuideStatus status;
  private Instant createdAt;
  private Instant updatedAt;
  private Long version;
  private List<GuideStep> steps;
}
