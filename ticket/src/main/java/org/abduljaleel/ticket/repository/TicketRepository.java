package org.abduljaleel.ticket.repository;

import org.abduljaleel.ticket.model.Category;
import org.abduljaleel.ticket.model.Ticket;
import org.abduljaleel.ticket.model.TicketStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.UUID;

public interface TicketRepository extends JpaRepository<Ticket, UUID> {
    @Query("""
            SELECT t FROM Ticket t
            WHERE (:submittedBy IS NULL OR t.submittedBy = :submittedBy)
              AND (:status IS NULL OR t.status = :status)
              AND (:category IS NULL OR t.category = :category)
            """)
    Page<Ticket> search(@Param("submittedBy") UUID submittedBy,
                        @Param("status") TicketStatus status,
                        @Param("category") Category category,
                        Pageable pageable);
    @Query("""
            SELECT t FROM Ticket t
            WHERE (:submittedBy IS NULL OR t.submittedBy = :submittedBy)
              AND (:status IS NULL OR t.status = :status)
              AND (:category IS NULL OR t.category = :category)
              AND (LOWER(t.title) LIKE :pattern ESCAPE '!'
                   OR LOWER(CAST(t.id AS string)) LIKE :pattern ESCAPE '!')
            """)
    Page<Ticket> searchText(@Param("submittedBy") UUID submittedBy,
                            @Param("status") TicketStatus status,
                            @Param("category") Category category,
                            @Param("pattern") String pattern,
                            Pageable pageable);
}
