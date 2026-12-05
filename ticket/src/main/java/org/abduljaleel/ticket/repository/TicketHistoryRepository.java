package org.abduljaleel.ticket.repository;

import org.abduljaleel.ticket.model.TicketHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface TicketHistoryRepository extends JpaRepository<TicketHistory, UUID> {
    List<TicketHistory> findByTicketIdOrderByOccurredAtAscIdAsc(UUID ticketId);
    void deleteByTicketId(UUID ticketId);
}