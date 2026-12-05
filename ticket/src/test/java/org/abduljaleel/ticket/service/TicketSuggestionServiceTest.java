package org.abduljaleel.ticket.service;

import feign.FeignException;
import org.abduljaleel.ticket.client.KnowledgeClient;
import org.abduljaleel.ticket.dto.*;
import org.abduljaleel.ticket.exception.TicketNotFoundException;
import org.abduljaleel.ticket.model.Category;
import org.abduljaleel.ticket.model.Role;
import org.abduljaleel.ticket.security.AuthenticatedUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TicketSuggestionServiceTest {
    @Mock private TicketService ticketService;
    @Mock private KnowledgeClient knowledgeClient;
    @InjectMocks private TicketSuggestionService service;

    private final UUID id = UUID.randomUUID();
    private final AuthenticatedUser user = new AuthenticatedUser(UUID.randomUUID(), "learner@test.fr", Role.LEARNER);

    @Test
    void suggestionsUseTheCategoryOfTheAccessibleTicket() {
        accessibleTicket();
        GuideSuggestion guide = guide("wifi-guide", Category.NETWORK, "PUBLISHED");
        when(knowledgeClient.findGuides(Category.NETWORK, "PUBLISHED", 0, 5))
                .thenReturn(new GuideSuggestionPage(List.of(guide)));
        List<GuideSuggestion> result = service.suggest(id, user);
        assertEquals(1, result.size());
        assertEquals("wifi-guide", result.get(0).getId());
        verify(ticketService).get(id, user);
        verify(knowledgeClient).findGuides(Category.NETWORK, "PUBLISHED", 0, 5);
    }

    @Test
    void draftsAndDifferentCategoriesAreExcluded() {
        accessibleTicket();
        var published = guide("published", Category.NETWORK, "PUBLISHED");
        var draft = guide("draft", Category.NETWORK, "DRAFT");
        var differentCategory = guide("keyboard", Category.HARDWARE, "PUBLISHED");
        when(knowledgeClient.findGuides(Category.NETWORK, "PUBLISHED", 0, 5))
                .thenReturn(new GuideSuggestionPage(List.of(published, draft, differentCategory)));
        assertEquals(List.of(published), service.suggest(id, user));
    }

    @Test
    void atMostFiveGuidesAreReturned() {
        accessibleTicket();
        var content = IntStream.range(0, 8)
                .mapToObj(number -> guide("guide-" + number, Category.NETWORK, "PUBLISHED")).toList();
        when(knowledgeClient.findGuides(Category.NETWORK, "PUBLISHED", 0, 5))
                .thenReturn(new GuideSuggestionPage(content));
        assertEquals(5, service.suggest(id, user).size());
    }

    @Test
    void noMatchingGuidesReturnsAnEmptyList() {
        accessibleTicket();
        when(knowledgeClient.findGuides(Category.NETWORK, "PUBLISHED", 0, 5))
                .thenReturn(new GuideSuggestionPage(List.of()));
        assertTrue(service.suggest(id, user).isEmpty());
    }

    @Test
    void missingResponseContentReturnsAnEmptyList() {
        accessibleTicket();
        when(knowledgeClient.findGuides(Category.NETWORK, "PUBLISHED", 0, 5))
                .thenReturn(null, new GuideSuggestionPage());
        assertTrue(service.suggest(id, user).isEmpty());
        assertTrue(service.suggest(id, user).isEmpty());
    }

    @Test
    void knowledgeFailureReturnsAnEmptyList() {
        accessibleTicket();
        when(knowledgeClient.findGuides(Category.NETWORK, "PUBLISHED", 0, 5))
                .thenThrow(mock(FeignException.class));
        assertTrue(service.suggest(id, user).isEmpty());
    }

    @Test
    void forbiddenTicketDoesNotTriggerAKnowledgeRequest() {
        when(ticketService.get(id, user)).thenThrow(new AccessDeniedException("Ticket access denied."));
        assertThrows(AccessDeniedException.class, () -> service.suggest(id, user));
        verifyNoInteractions(knowledgeClient);
    }

    @Test
    void unknownTicketDoesNotTriggerAKnowledgeRequest() {
        when(ticketService.get(id, user)).thenThrow(new TicketNotFoundException());
        assertThrows(TicketNotFoundException.class, () -> service.suggest(id, user));
        verifyNoInteractions(knowledgeClient);
    }

    private void accessibleTicket() {
        TicketResponse ticket = new TicketResponse();
        ticket.setCategory(Category.NETWORK);
        when(ticketService.get(id, user)).thenReturn(ticket);
    }

    private GuideSuggestion guide(String guideId, Category category, String status) {
        return new GuideSuggestion(guideId, "Guide title", "Guide summary", category, status);
    }
}