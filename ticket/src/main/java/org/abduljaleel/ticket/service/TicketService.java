package org.abduljaleel.ticket.service;

import lombok.RequiredArgsConstructor;
import org.abduljaleel.ticket.dto.*;
import org.abduljaleel.ticket.exception.InvalidTicketStatusException;
import org.abduljaleel.ticket.exception.TicketNotFoundException;
import org.abduljaleel.ticket.exception.TicketVersionConflictException;
import org.abduljaleel.ticket.model.Role;
import org.abduljaleel.ticket.model.Ticket;
import org.abduljaleel.ticket.model.TicketHistory;
import org.abduljaleel.ticket.model.TicketStatus;
import org.abduljaleel.ticket.repository.TicketHistoryRepository;
import org.abduljaleel.ticket.repository.TicketRepository;
import org.abduljaleel.ticket.security.AuthenticatedUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TicketService {
    private final TicketRepository ticketRepository;
    private final TicketHistoryRepository historyRepository;

    @Transactional
    public TicketResponse create(CreateTicketRequest request, AuthenticatedUser user) {
        requireLearner(user);
        Ticket ticket = new Ticket();
        ticket.setSubmittedBy(user.getId());
        ticket.setTitle(request.getTitle().strip());
        ticket.setDescription(request.getDescription().strip());
        ticket.setCategory(request.getCategory());
        ticketRepository.saveAndFlush(ticket);
        recordHistory(ticket, user.getId(), null);
        return TicketResponse.from(ticket);
    }

    public TicketPageResponse list(
            TicketSearchRequest request,
            AuthenticatedUser user) {
        UUID owner = user.getRole() == Role.SUPPORT
                ? null
                : user.getId();
        var pageable = PageRequest.of(
                request.getPage(),
                request.getSize(),
                Sort.by(Sort.Direction.DESC, "createdAt")
                        .and(Sort.by("id"))
        );
        Page<Ticket> page;
        if (request.getQ() == null || request.getQ().isBlank()) {
            page = ticketRepository.search(
                    owner,
                    request.getStatus(),
                    request.getCategory(),
                    pageable
            );
        } else {
            String q = request.getQ().strip().toLowerCase(Locale.ROOT);

            if (q.startsWith("cd-")) {
                q = q.substring(3);
            }

            String pattern = "%"
                    + q.replace("!", "!!")
                    .replace("%", "!%")
                    .replace("_", "!_")
                    + "%";

            page = ticketRepository.searchText(
                    owner,
                    request.getStatus(),
                    request.getCategory(),
                    pattern,
                    pageable
            );
        }
        return new TicketPageResponse(
                page.getContent().stream()
                        .map(TicketResponse::from)
                        .toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }

    public TicketResponse get(UUID id, AuthenticatedUser user) {
        return TicketResponse.from(findReadable(id, user));
    }

    public List<TicketHistoryResponse> history(UUID id, AuthenticatedUser user) {
        findReadable(id, user);
        return historyRepository.findByTicketIdOrderByOccurredAtAscIdAsc(id).stream()
                .map(TicketHistoryResponse::from).toList();
    }

    @Transactional
    public TicketResponse update(UUID id, UpdateTicketRequest request, AuthenticatedUser user) {
        Ticket ticket = findReadable(id, user);
        requireOwner(ticket, user);
        requireStatus(ticket, TicketStatus.OPEN);
        requireVersion(ticket, request.getVersion());
        ticket.setTitle(request.getTitle().strip());
        ticket.setDescription(request.getDescription().strip());
        ticket.setCategory(request.getCategory());
        ticketRepository.saveAndFlush(ticket);
        return TicketResponse.from(ticket);
    }

    @Transactional
    public void delete(UUID id, VersionRequest request, AuthenticatedUser user) {
        Ticket ticket = findReadable(id, user);
        requireOwner(ticket, user);
        requireStatus(ticket, TicketStatus.OPEN);
        requireVersion(ticket, request.getVersion());
        historyRepository.deleteByTicketId(id);
        historyRepository.flush();
        ticketRepository.delete(ticket);
        ticketRepository.flush();
    }

    @Transactional
    public TicketResponse take(UUID id, VersionRequest request, AuthenticatedUser user) {
        requireSupport(user);
        Ticket ticket = find(id);
        requireStatus(ticket, TicketStatus.OPEN);
        requireVersion(ticket, request.getVersion());
        ticket.setAssignedTo(user.getId());
        ticket.setStatus(TicketStatus.IN_PROGRESS);
        ticketRepository.saveAndFlush(ticket);
        recordHistory(ticket, user.getId(), TicketStatus.OPEN);
        return TicketResponse.from(ticket);
    }

    @Transactional
    public TicketResponse resolve(UUID id, ResolveTicketRequest request, AuthenticatedUser user) {
        requireSupport(user);
        Ticket ticket = find(id);
        requireStatus(ticket, TicketStatus.IN_PROGRESS);
        if (!user.getId().equals(ticket.getAssignedTo())) {
            throw new AccessDeniedException("Only the assigned Support agent can resolve this ticket.");
        }
        requireVersion(ticket, request.getVersion());
        ticket.setResolution(request.getResolution().strip());
        ticket.setResolvedAt(LocalDateTime.now(ZoneOffset.UTC));
        ticket.setStatus(TicketStatus.RESOLVED);
        ticketRepository.saveAndFlush(ticket);
        recordHistory(ticket, user.getId(), TicketStatus.IN_PROGRESS);
        return TicketResponse.from(ticket);
    }

    private Ticket find(UUID id) {
        return ticketRepository.findById(id).orElseThrow(TicketNotFoundException::new);
    }

    private Ticket findReadable(UUID id, AuthenticatedUser user) {
        Ticket ticket = find(id);
        if (user.getRole() != Role.SUPPORT && !user.getId().equals(ticket.getSubmittedBy())) {
            throw new AccessDeniedException("You cannot access another learner's ticket.");
        }
        return ticket;
    }

    private void requireLearner(AuthenticatedUser user) {
        if (user.getRole() != Role.LEARNER) {
            throw new AccessDeniedException("Only a Learner can create a ticket.");
        }
    }

    private void requireSupport(AuthenticatedUser user) {
        if (user.getRole() != Role.SUPPORT) {
            throw new AccessDeniedException("Support access is required.");
        }
    }

    private void requireOwner(Ticket ticket, AuthenticatedUser user) {
        if (user.getRole() != Role.LEARNER || !user.getId().equals(ticket.getSubmittedBy())) {
            throw new AccessDeniedException("Only the ticket owner can edit or delete it.");
        }
    }

    private void requireStatus(Ticket ticket, TicketStatus expected) {
        if (ticket.getStatus() != expected) {
            throw new InvalidTicketStatusException();
        }
    }

    private void requireVersion(Ticket ticket, Long expected) {
        if (expected == null || !Objects.equals(ticket.getVersion(), expected)) {
            throw new TicketVersionConflictException();
        }
    }

    private void recordHistory(Ticket ticket, UUID userId, TicketStatus previousStatus) {
        TicketHistory history = new TicketHistory();
        history.setTicket(ticket);
        history.setPerformedBy(userId);
        history.setOccurredAt(ticket.getUpdatedAt());
        history.setPreviousStatus(previousStatus);
        history.setNewStatus(ticket.getStatus());
        historyRepository.saveAndFlush(history);
    }
}