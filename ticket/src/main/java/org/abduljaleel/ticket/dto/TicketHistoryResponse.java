package org.abduljaleel.ticket.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.abduljaleel.ticket.model.TicketHistory;
import org.abduljaleel.ticket.model.TicketStatus;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TicketHistoryResponse {
    private UUID id;
    private UUID performedBy;
    private LocalDateTime occurredAt;
    private TicketStatus previousStatus;
    private TicketStatus newStatus;

    public static TicketHistoryResponse from(TicketHistory history) {
        return new TicketHistoryResponse(history.getId(), history.getPerformedBy(),
                history.getOccurredAt(), history.getPreviousStatus(), history.getNewStatus());
    }
}