package org.abduljaleel.frontend.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.abduljaleel.frontend.model.Category;
import org.abduljaleel.frontend.model.TicketStatus;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor

public class TicketResponse  {
  private UUID id;
  private UUID submittedBy;
  private UUID assignedTo;
  private String title;
  private String description;
  private Category category;
  private TicketStatus status;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;
  private String resolution;
  private LocalDateTime resolvedAt;
  private Long version;

  public String getReference() {
    return "CD-" + id.toString().substring(0, 8).toUpperCase(Locale.ROOT);
  }
}
