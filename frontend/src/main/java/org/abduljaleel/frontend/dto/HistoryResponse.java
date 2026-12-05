package org.abduljaleel.frontend.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.abduljaleel.frontend.model.TicketStatus;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor

public class HistoryResponse  {
  private UUID id;
  private UUID performedBy;
  private LocalDateTime occurredAt;
  private TicketStatus previousStatus;
  private TicketStatus newStatus;
}
