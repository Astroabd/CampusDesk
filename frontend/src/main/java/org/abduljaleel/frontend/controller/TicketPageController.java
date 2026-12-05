package org.abduljaleel.frontend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.abduljaleel.frontend.client.ApiClient;
import org.abduljaleel.frontend.client.ApiFailure;
import org.abduljaleel.frontend.client.RequestBodies;
import org.abduljaleel.frontend.dto.*;
import org.abduljaleel.frontend.security.FrontUser;
import org.abduljaleel.frontend.service.UserNameService;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.*;

@Controller
@RequiredArgsConstructor
public class TicketPageController {
  private final ApiClient api;
  private final UserNameService userNameService;

  @GetMapping("/tickets")
  public String list(
      @AuthenticationPrincipal FrontUser user,
      @Valid @ModelAttribute("search") TicketSearch search,
      Model model) {
    String path =
        UriComponentsBuilder.fromPath("/api/v1/tickets")
            .queryParam("page", search.getPage())
            .queryParam("size", search.getSize())
            .queryParamIfPresent("q", Optional.ofNullable(search.getQ()).map(q -> "{searchText}"))
            .queryParamIfPresent("status", Optional.ofNullable(search.getStatus()))
            .queryParamIfPresent("category", Optional.ofNullable(search.getCategory()))
            .encode()
            .buildAndExpand(Map.of("searchText", Objects.toString(search.getQ(), "")))
            .toUriString();
    PageResponse<TicketResponse> page =
        api.get(path, new ParameterizedTypeReference<PageResponse<TicketResponse>>() {}, user);
    model.addAttribute("page", page);
    List<UUID> userIds = new ArrayList<>();
    for (TicketResponse ticket : page.getContent()) {
      userIds.add(ticket.getSubmittedBy());
      userIds.add(ticket.getAssignedTo());
    }
    model.addAttribute("names", userNameService.resolve(userIds, user));
    return "tickets";
  }

  @GetMapping("/tickets/new")
  public String create(Model model) {
    model.addAttribute("ticketRequest", new TicketRequest());
    model.addAttribute("editing", false);
    return "ticket-form";
  }

  @PostMapping("/tickets")
  public String create(
      @AuthenticationPrincipal FrontUser user,
      @Valid @ModelAttribute TicketRequest ticketRequest,
      BindingResult result,
      Model model,
      RedirectAttributes flash) {
    model.addAttribute("editing", false);
    if (result.hasErrors()) return "ticket-form";
    try {
      TicketResponse ticket =
          api.send(HttpMethod.POST, "/api/v1/tickets", RequestBodies.ticket(ticketRequest, false), TicketResponse.class, user);
      flash.addFlashAttribute("success", "Ticket created.");
      return "redirect:/tickets/" + ticket.getId();
    } catch (ApiFailure e) {
      formFailure(e, result);
      return "ticket-form";
    }
  }

  @GetMapping("/tickets/{id}")
  public String detail(
      @PathVariable UUID id, @AuthenticationPrincipal FrontUser user, Model model) {
    TicketResponse ticket = api.get("/api/v1/tickets/" + id, TicketResponse.class, user);
    model.addAttribute("ticket", ticket);
    model.addAttribute("resolveMode", false);
    List<HistoryResponse> history =
        api.get(
            "/api/v1/tickets/" + id + "/history",
            new ParameterizedTypeReference<List<HistoryResponse>>() {},
            user);
    model.addAttribute("history", history);
    List<UUID> userIds = new ArrayList<>();
    userIds.add(ticket.getSubmittedBy());
    userIds.add(ticket.getAssignedTo());
    history.forEach(event -> userIds.add(event.getPerformedBy()));
    model.addAttribute("names", userNameService.resolve(userIds, user));
    try {
      var suggestions = api.get("/api/v1/tickets/" + id + "/suggestions",
          new ParameterizedTypeReference<List<GuideResponse>>() {}, user);
      model.addAttribute("suggestions", suggestions);
    } catch (ApiFailure e) {
      if (e.getStatus() != 503) throw e;
      model.addAttribute("suggestionsUnavailable", true);
    }
    return "ticket-detail";
  }

  @GetMapping("/tickets/{id}/edit")
  public String edit(@PathVariable UUID id, @AuthenticationPrincipal FrontUser user, Model model) {
    TicketResponse t = api.get("/api/v1/tickets/" + id, TicketResponse.class, user);
    if (t.getStatus() != org.abduljaleel.frontend.model.TicketStatus.OPEN)
      throw new ApiFailure(409, "This ticket can no longer be edited or deleted.", Map.of());
    model.addAttribute(
        "ticketRequest",
        new TicketRequest(t.getTitle(), t.getDescription(), t.getCategory(), t.getVersion()));
    model.addAttribute("editing", true);
    model.addAttribute("ticketId", id);
    return "ticket-form";
  }

  @PostMapping("/tickets/{id}/edit")
  public String edit(
      @PathVariable UUID id,
      @AuthenticationPrincipal FrontUser user,
      @Valid @ModelAttribute TicketRequest ticketRequest,
      BindingResult result,
      Model model,
      RedirectAttributes flash) {
    model.addAttribute("editing", true);
    model.addAttribute("ticketId", id);
    if (result.hasErrors()) return "ticket-form";
    try {
      api.send(HttpMethod.PUT, "/api/v1/tickets/" + id, RequestBodies.ticket(ticketRequest, true), TicketResponse.class, user);
      flash.addFlashAttribute("success", "Ticket updated.");
      return "redirect:/tickets/" + id;
    } catch (ApiFailure e) {
      if (e.getStatus() == 409) model.addAttribute("reloadUrl", "/tickets/" + id + "/edit");
      formFailure(e, result);
      return "ticket-form";
    }
  }

  @PostMapping("/tickets/{id}/delete")
  public String delete(
      @PathVariable UUID id,
      @AuthenticationPrincipal FrontUser user,
      @Valid @ModelAttribute VersionRequest version,
      RedirectAttributes flash) {
    api.send(HttpMethod.DELETE, "/api/v1/tickets/" + id, version, Void.class, user);
    flash.addFlashAttribute("success", "Ticket deleted.");
    return "redirect:/tickets";
  }

  @PostMapping("/tickets/{id}/take")
  public String take(
      @PathVariable UUID id,
      @AuthenticationPrincipal FrontUser user,
      @Valid @ModelAttribute VersionRequest version,
      RedirectAttributes flash) {
    api.send(
        HttpMethod.POST, "/api/v1/tickets/" + id + "/take", version, TicketResponse.class, user);
    flash.addFlashAttribute("success", "Ticket assigned to you.");
    return "redirect:/tickets/" + id;
  }

  @GetMapping("/tickets/{id}/resolve")
  public String resolve(
      @PathVariable UUID id, @AuthenticationPrincipal FrontUser user, Model model) {
    TicketResponse t = api.get("/api/v1/tickets/" + id, TicketResponse.class, user);
    if (t.getStatus() != org.abduljaleel.frontend.model.TicketStatus.IN_PROGRESS)
      throw new ApiFailure(409, "Only in-progress tickets can be resolved.", Map.of());
    detail(id, user, model);
    model.addAttribute("resolveMode", true);
    model.addAttribute("resolutionRequest", new ResolutionRequest(null, t.getVersion()));
    return "ticket-detail";
  }

  @PostMapping("/tickets/{id}/resolve")
  public String resolve(
      @PathVariable UUID id,
      @AuthenticationPrincipal FrontUser user,
      @Valid @ModelAttribute ResolutionRequest resolutionRequest,
      BindingResult result,
      Model model,
      RedirectAttributes flash) {
    if (!result.hasErrors())
      try {
        api.send(
            HttpMethod.POST,
            "/api/v1/tickets/" + id + "/resolve",
            resolutionRequest,
            TicketResponse.class,
            user);
        flash.addFlashAttribute("success", "Ticket resolved.");
        return "redirect:/tickets/" + id;
      } catch (ApiFailure e) {
        if (e.getStatus() == 409) model.addAttribute("reloadUrl", "/tickets/" + id + "/resolve");
        formFailure(e, result);
      }
    detail(id, user, model);
    model.addAttribute("resolveMode", true);
    return "ticket-detail";
  }

  private void formFailure(ApiFailure e, BindingResult result) {
    if (e.getStatus() == 401 || e.getStatus() == 403 || e.getStatus() == 404) throw e;
    result.reject("api", e.getStatus() == 409 ? "This record has changed or its status no longer allows this action. Your changes have not been saved. Reload the latest record before trying again." : e.getMessage());
    e.getFieldErrors().forEach((field, message) -> result.rejectValue(field, "api", message));
  }
}
