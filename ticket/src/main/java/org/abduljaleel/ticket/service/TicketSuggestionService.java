package org.abduljaleel.ticket.service;

import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.abduljaleel.ticket.client.KnowledgeClient;
import org.abduljaleel.ticket.dto.GuideSuggestion;
import org.abduljaleel.ticket.dto.GuideSuggestionPage;
import org.abduljaleel.ticket.dto.TicketResponse;
import org.abduljaleel.ticket.security.AuthenticatedUser;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class TicketSuggestionService {
    private final TicketService ticketService;
    private final KnowledgeClient knowledgeClient;

    public List<GuideSuggestion> suggest(UUID ticketId, AuthenticatedUser user) {
        // Reuse Ticket's existing ownership/Support access check before calling Knowledge.
        TicketResponse ticket = ticketService.get(ticketId, user);
        try {
            GuideSuggestionPage page = knowledgeClient.findGuides(ticket.getCategory(), "PUBLISHED", 0, 5);
            if (page == null || page.getContent() == null) {
                return List.of();
            }
            return page.getContent().stream()
                    .filter(Objects::nonNull)
                    .filter(guide -> "PUBLISHED".equals(guide.getStatus()))
                    .filter(guide -> guide.getCategory() == ticket.getCategory())
                    .limit(5)
                    .toList();
        } catch (FeignException exception) {
            log.warn("Guide suggestions unavailable for category {} ({})",
                    ticket.getCategory(), exception.getClass().getSimpleName());
            return List.of();
        }
    }
}