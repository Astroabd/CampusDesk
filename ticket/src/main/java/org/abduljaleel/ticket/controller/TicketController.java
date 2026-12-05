package org.abduljaleel.ticket.controller;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.abduljaleel.ticket.dto.*;
import org.abduljaleel.ticket.security.AuthenticatedUser;
import org.abduljaleel.ticket.service.TicketService;
import org.abduljaleel.ticket.service.TicketSuggestionService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/tickets")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class TicketController {
    private final TicketService ticketService;
    private final TicketSuggestionService ticketSuggestionService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TicketResponse create(@Valid @RequestBody CreateTicketRequest request,
                                 @AuthenticationPrincipal AuthenticatedUser user) {
        return ticketService.create(request, user);
    }

    @GetMapping
    public TicketPageResponse list(@Valid @ModelAttribute TicketSearchRequest request,
                                   @AuthenticationPrincipal AuthenticatedUser user) {
        return ticketService.list(request, user);
    }
    //lo

    @GetMapping("/{id}")
    public TicketResponse get(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser user) {
        return ticketService.get(id, user);
    }

    @GetMapping("/{id}/suggestions")
    public List<GuideSuggestion> suggestions(@PathVariable UUID id,
                                             @AuthenticationPrincipal AuthenticatedUser user) {
        return ticketSuggestionService.suggest(id, user);
    }

    @GetMapping("/{id}/history")
    public List<TicketHistoryResponse> history(@PathVariable UUID id,
                                               @AuthenticationPrincipal AuthenticatedUser user) {
        return ticketService.history(id, user);
    }

    @PutMapping("/{id}")
    public TicketResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateTicketRequest request,
                                 @AuthenticationPrincipal AuthenticatedUser user) {
        return ticketService.update(id, request, user);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id, @Valid @RequestBody VersionRequest request,
                       @AuthenticationPrincipal AuthenticatedUser user) {
        ticketService.delete(id, request, user);
    }

    @PostMapping("/{id}/take")
    public TicketResponse take(@PathVariable UUID id, @Valid @RequestBody VersionRequest request,
                               @AuthenticationPrincipal AuthenticatedUser user) {
        return ticketService.take(id, request, user);
    }

    @PostMapping("/{id}/resolve")
    public TicketResponse resolve(@PathVariable UUID id, @Valid @RequestBody ResolveTicketRequest request,
                                  @AuthenticationPrincipal AuthenticatedUser user) {
        return ticketService.resolve(id, request, user);
    }
}