package org.abduljaleel.ticket.service;

import org.abduljaleel.ticket.dto.*;
import org.abduljaleel.ticket.exception.*;
import org.abduljaleel.ticket.model.*;
import org.abduljaleel.ticket.repository.TicketHistoryRepository;
import org.abduljaleel.ticket.repository.TicketRepository;
import org.abduljaleel.ticket.security.AuthenticatedUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TicketServiceTest {
    @Mock private TicketRepository ticketRepository;
    @Mock private TicketHistoryRepository historyRepository;
    @InjectMocks private TicketService service;

    private final AuthenticatedUser learner = new AuthenticatedUser(UUID.randomUUID(), "learner@test.fr", Role.LEARNER);
    private final AuthenticatedUser support = new AuthenticatedUser(UUID.randomUUID(), "support@test.fr", Role.SUPPORT);

    @Test
    void createSavesAnOpenTicketAndItsInitialHistory() {
        CreateTicketRequest request = new CreateTicketRequest();
        request.setTitle("  Wi-Fi issue  ");
        request.setDescription("  Cannot connect  ");
        request.setCategory(Category.NETWORK);
        when(ticketRepository.saveAndFlush(any(Ticket.class))).thenAnswer(invocation -> {
            Ticket saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            saved.setVersion(0L);
            saved.setUpdatedAt(LocalDateTime.now());
            return saved;
        });
        TicketResponse result = service.create(request, learner);
        assertEquals("Wi-Fi issue", result.getTitle());
        assertEquals("Cannot connect", result.getDescription());
        assertEquals(learner.getId(), result.getSubmittedBy());
        assertEquals(TicketStatus.OPEN, result.getStatus());
        assertNull(result.getAssignedTo());
        ArgumentCaptor<TicketHistory> history = ArgumentCaptor.forClass(TicketHistory.class);
        verify(historyRepository).saveAndFlush(history.capture());
        assertNull(history.getValue().getPreviousStatus());
        assertEquals(TicketStatus.OPEN, history.getValue().getNewStatus());
        assertEquals(learner.getId(), history.getValue().getPerformedBy());
    }

    @Test
    void supportCannotCreateATicket() {
        assertThrows(AccessDeniedException.class, () -> service.create(new CreateTicketRequest(), support));
        verifyNoInteractions(ticketRepository, historyRepository);
    }

    @Test
    void learnerCanReadTheirOwnTicket() {
        Ticket ticket = existingTicket(TicketStatus.OPEN);
        assertEquals(ticket.getId(), service.get(ticket.getId(), learner).getId());
    }

    @Test
    void learnerCannotReadAnotherLearnersTicket() {
        Ticket ticket = existingTicket(TicketStatus.OPEN);
        AuthenticatedUser other = new AuthenticatedUser(UUID.randomUUID(), "other@test.fr", Role.LEARNER);
        assertThrows(AccessDeniedException.class, () -> service.get(ticket.getId(), other));
    }

    @Test
    void supportCanReadAnyTicket() {
        Ticket ticket = existingTicket(TicketStatus.OPEN);
        assertEquals(ticket.getId(), service.get(ticket.getId(), support).getId());
    }

    @Test
    void unknownTicketReturnsNotFound() {
        UUID id = UUID.randomUUID();
        when(ticketRepository.findById(id)).thenReturn(Optional.empty());
        assertThrows(TicketNotFoundException.class, () -> service.get(id, learner));
    }

    @Test
    void listRestrictsLearnersToTheirOwnTickets() {
        when(ticketRepository.search(eq(learner.getId()), isNull(), isNull(), any()))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));
        assertEquals(0, service.list(new TicketSearchRequest(), learner).getTotalElements());
        verify(ticketRepository).search(eq(learner.getId()), isNull(), isNull(), any());
    }

    @Test
    void ownerCanUpdateAnOpenTicket() {
        Ticket ticket = existingTicket(TicketStatus.OPEN);
        UpdateTicketRequest request = new UpdateTicketRequest();
        request.setTitle("New title");
        request.setDescription("New description");
        request.setCategory(Category.HARDWARE);
        request.setVersion(0L);
        assertEquals("New title", service.update(ticket.getId(), request, learner).getTitle());
        verify(ticketRepository).saveAndFlush(ticket);
        verifyNoInteractions(historyRepository);
    }

    @Test
    void ticketCannotBeEditedAfterItIsTaken() {
        Ticket ticket = existingTicket(TicketStatus.IN_PROGRESS);
        assertThrows(InvalidTicketStatusException.class,
                () -> service.update(ticket.getId(), new UpdateTicketRequest(), learner));
    }

    @Test
    void supportCannotEditALearnersTicket() {
        Ticket ticket = existingTicket(TicketStatus.OPEN);
        assertThrows(AccessDeniedException.class,
                () -> service.update(ticket.getId(), new UpdateTicketRequest(), support));
    }

    @Test
    void ownerCanDeleteAnOpenTicketWithItsHistory() {
        Ticket ticket = existingTicket(TicketStatus.OPEN);
        service.delete(ticket.getId(), version(0), learner);
        verify(historyRepository).deleteByTicketId(ticket.getId());
        verify(ticketRepository).delete(ticket);
    }

    @Test
    void supportCanTakeAnOpenTicket() {
        Ticket ticket = existingTicket(TicketStatus.OPEN);
        TicketResponse result = service.take(ticket.getId(), version(0), support);
        assertEquals(TicketStatus.IN_PROGRESS, result.getStatus());
        assertEquals(support.getId(), result.getAssignedTo());
        verify(historyRepository).saveAndFlush(any(TicketHistory.class));
    }

    @Test
    void learnerCannotTakeATicket() {
        assertThrows(AccessDeniedException.class, () -> service.take(UUID.randomUUID(), version(0), learner));
        verifyNoInteractions(ticketRepository);
    }

    @Test
    void ticketCannotBeTakenTwice() {
        Ticket ticket = existingTicket(TicketStatus.IN_PROGRESS);
        assertThrows(InvalidTicketStatusException.class,
                () -> service.take(ticket.getId(), version(0), support));
    }

    @Test
    void staleVersionRejectsAnUpdate() {
        Ticket ticket = existingTicket(TicketStatus.OPEN);
        ticket.setVersion(1L);
        assertThrows(TicketVersionConflictException.class,
                () -> service.take(ticket.getId(), version(0), support));
        verify(ticketRepository, never()).saveAndFlush(any());
    }

    @Test
    void assignedSupportCanResolveATicket() {
        Ticket ticket = existingTicket(TicketStatus.IN_PROGRESS);
        ticket.setAssignedTo(support.getId());
        ResolveTicketRequest request = resolution();
        TicketResponse result = service.resolve(ticket.getId(), request, support);
        assertEquals(TicketStatus.RESOLVED, result.getStatus());
        assertEquals("Network settings corrected.", result.getResolution());
        assertNotNull(result.getResolvedAt());
        verify(historyRepository).saveAndFlush(any(TicketHistory.class));
    }

    @Test
    void anotherSupportAgentCannotResolveTheTicket() {
        Ticket ticket = existingTicket(TicketStatus.IN_PROGRESS);
        ticket.setAssignedTo(UUID.randomUUID());
        assertThrows(AccessDeniedException.class,
                () -> service.resolve(ticket.getId(), resolution(), support));
    }

    @Test
    void resolutionIsFinal() {
        Ticket ticket = existingTicket(TicketStatus.RESOLVED);
        assertThrows(InvalidTicketStatusException.class,
                () -> service.resolve(ticket.getId(), resolution(), support));
    }

    @Test
    void ownerCanReadHistory() {
        Ticket ticket = existingTicket(TicketStatus.OPEN);
        when(historyRepository.findByTicketIdOrderByOccurredAtAscIdAsc(ticket.getId())).thenReturn(List.of());
        assertTrue(service.history(ticket.getId(), learner).isEmpty());
    }

    private Ticket existingTicket(TicketStatus status) {
        Ticket ticket = new Ticket();
        ticket.setId(UUID.randomUUID());
        ticket.setSubmittedBy(learner.getId());
        ticket.setTitle("Wi-Fi issue");
        ticket.setDescription("Cannot connect");
        ticket.setCategory(Category.NETWORK);
        ticket.setStatus(status);
        ticket.setVersion(0L);
        ticket.setUpdatedAt(LocalDateTime.now());
        when(ticketRepository.findById(ticket.getId())).thenReturn(Optional.of(ticket));
        return ticket;
    }

    private VersionRequest version(long value) {
        VersionRequest request = new VersionRequest();
        request.setVersion(value);
        return request;
    }

    private ResolveTicketRequest resolution() {
        ResolveTicketRequest request = new ResolveTicketRequest();
        request.setResolution("  Network settings corrected.  ");
        request.setVersion(0L);
        return request;
    }
}