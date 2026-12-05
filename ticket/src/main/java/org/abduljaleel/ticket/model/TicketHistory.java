package org.abduljaleel.ticket.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "ticket_history")
@Getter
@Setter
@NoArgsConstructor
public class TicketHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "history_id", nullable = false, updatable = false, length = 36, columnDefinition = "CHAR(36)")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_id", nullable = false, columnDefinition = "CHAR(36)",
            foreignKey = @ForeignKey(name = "fk_ticket_history_ticket"))
    private Ticket ticket;

    @Column(name = "performed_by", nullable = false, length = 36, columnDefinition = "CHAR(36)")
    private UUID performedBy;

    @Column(name = "occurred_at", nullable = false, columnDefinition = "DATETIME(3)")
    private LocalDateTime occurredAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", columnDefinition = "VARCHAR(30)")
    private TicketStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, columnDefinition = "VARCHAR(30)")
    private TicketStatus newStatus;
}