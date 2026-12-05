package org.abduljaleel.ticket.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.abduljaleel.ticket.model.Category;
import org.abduljaleel.ticket.model.Ticket;
import org.abduljaleel.ticket.model.TicketStatus;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TicketResponse {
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

    public static TicketResponse from(Ticket ticket) {
        return new TicketResponse(ticket.getId(), ticket.getSubmittedBy(), ticket.getAssignedTo(),
                ticket.getTitle(), ticket.getDescription(), ticket.getCategory(), ticket.getStatus(),
                ticket.getCreatedAt(), ticket.getUpdatedAt(), ticket.getResolution(),
                ticket.getResolvedAt(), ticket.getVersion());
    }
}