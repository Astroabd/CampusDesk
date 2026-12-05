package org.abduljaleel.frontend.controller;

import jakarta.validation.Valid;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.abduljaleel.frontend.client.*;
import org.abduljaleel.frontend.security.FrontUser;
import org.abduljaleel.frontend.dto.*;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

@Controller
@RequiredArgsConstructor
public class GuidePageController {
  private final ApiClient api;

  @InitBinder("guideRequest")
  public void guideBinding(org.springframework.web.bind.WebDataBinder binder) {
    binder.setAutoGrowCollectionLimit(30);
  }

  @GetMapping({"/guides", "/manage/guides"})
  public String list(
      @AuthenticationPrincipal FrontUser user,
      @Valid @ModelAttribute("search") GuideSearch search,
      jakarta.servlet.http.HttpServletRequest request,
      Model model) {
    boolean management = request.getServletPath().startsWith("/manage");
    search.setManagement(management);
    String path =
        UriComponentsBuilder.fromPath("/api/v1/guides")
            .queryParamIfPresent("status", management ? Optional.ofNullable(search.getStatus()) : Optional.of("PUBLISHED"))
            .queryParam("page", search.getPage())
            .queryParam("size", search.getSize())
            .queryParamIfPresent("q", Optional.ofNullable(search.getQ()).map(q -> "{searchText}"))
            .queryParamIfPresent("category", Optional.ofNullable(search.getCategory()))
            .encode()
            .buildAndExpand(Map.of("searchText", Objects.toString(search.getQ(), "")))
            .toUriString();
    model.addAttribute(
        "page",
        api.get(path, new ParameterizedTypeReference<PageResponse<GuideResponse>>() {}, user));
    model.addAttribute("management", management);
    return "guides";
  }

  @GetMapping({"/guides/{id}", "/manage/guides/{id}"})
  public String detail(
      @PathVariable UUID id, @AuthenticationPrincipal FrontUser user,
      jakarta.servlet.http.HttpServletRequest request, Model model) {
    boolean management = request.getServletPath().startsWith("/manage");
    GuideResponse guide = api.get("/api/v1/guides/" + id, GuideResponse.class, management ? user : null);
    model.addAttribute("guide", guide);
    model.addAttribute("management", management);
    return "guide-detail";
  }

  @GetMapping("/manage/guides/new")
  public String create(Model model) {
    GuideRequest form = new GuideRequest();
    form.setSteps(new ArrayList<>(List.of(new GuideStep(1, "", ""))));
    model.addAttribute("guideRequest", form);
    model.addAttribute("editing", false);
    return "guide-form";
  }

  @GetMapping("/manage/guides/{id}/edit")
  public String edit(
      @PathVariable UUID id, @AuthenticationPrincipal FrontUser user, Model model) {
    GuideResponse g = api.get("/api/v1/guides/" + id, GuideResponse.class, user);
    if (g.getStatus() != org.abduljaleel.frontend.model.GuideStatus.DRAFT) {
      return "redirect:/manage/guides/" + id;
    }
    model.addAttribute(
        "guideRequest",
        new GuideRequest(
            g.getTitle(), g.getSummary(), g.getCategory(), g.getSteps(), g.getVersion()));
    model.addAttribute("guide", g);
    model.addAttribute("editing", true);
    return "guide-form";
  }

  @PostMapping("/manage/guides")
  public String create(
      @AuthenticationPrincipal FrontUser user,
      @Valid @ModelAttribute GuideRequest guideRequest,
      BindingResult result,
      Model model,
      RedirectAttributes flash) {
    model.addAttribute("editing", false);
    if (result.hasErrors()) {
      ensureStep(guideRequest);
      return "guide-form";
    }
    try {
      GuideResponse g =
          api.send(HttpMethod.POST, "/api/v1/guides", RequestBodies.guide(guideRequest, false), GuideResponse.class, user);
      flash.addFlashAttribute("success", "Draft saved.");
      return "redirect:/manage/guides/" + g.getId();
    } catch (ApiFailure e) {
      failure(e, result);
      return "guide-form";
    }
  }

  @PostMapping("/manage/guides/{id}/edit")
  public String edit(
      @PathVariable UUID id,
      @AuthenticationPrincipal FrontUser user,
      @Valid @ModelAttribute GuideRequest guideRequest,
      BindingResult result,
      Model model,
      RedirectAttributes flash) {
    model.addAttribute("editing", true);
    model.addAttribute("guide", api.get("/api/v1/guides/" + id, GuideResponse.class, user));
    if (result.hasErrors()) {
      ensureStep(guideRequest);
      return "guide-form";
    }
    try {
      api.send(HttpMethod.PUT, "/api/v1/guides/" + id, RequestBodies.guide(guideRequest, true), GuideResponse.class, user);
      flash.addFlashAttribute("success", "Guide updated.");
      return "redirect:/manage/guides/" + id;
    } catch (ApiFailure e) {
      if (e.getStatus() == 409) model.addAttribute("reloadUrl", "/manage/guides/" + id + "/edit");
      failure(e, result);
      return "guide-form";
    }
  }

  @PostMapping("/manage/guides/{id}/publish")
  public String publish(
      @PathVariable UUID id,
      @AuthenticationPrincipal FrontUser user,
      @Valid @ModelAttribute VersionRequest version,
      RedirectAttributes flash) {
    api.send(
        HttpMethod.POST, "/api/v1/guides/" + id + "/publish", version, GuideResponse.class, user);
    flash.addFlashAttribute("success", "Guide published.");
    return "redirect:/manage/guides/" + id;
  }

  @PostMapping("/manage/guides/{id}/unpublish")
  public String unpublish(
      @PathVariable UUID id,
      @AuthenticationPrincipal FrontUser user,
      @Valid @ModelAttribute VersionRequest version,
      RedirectAttributes flash) {
    api.send(
        HttpMethod.POST, "/api/v1/guides/" + id + "/unpublish", version, GuideResponse.class, user);
    flash.addFlashAttribute("success", "Guide returned to draft.");
    return "redirect:/manage/guides/" + id;
  }

  @PostMapping("/manage/guides/{id}/delete")
  public String delete(
      @PathVariable UUID id,
      @AuthenticationPrincipal FrontUser user,
      @Valid @ModelAttribute VersionRequest version,
      RedirectAttributes flash) {
    api.send(HttpMethod.DELETE, "/api/v1/guides/" + id, version, Void.class, user);
    flash.addFlashAttribute("success", "Guide deleted.");
    return "redirect:/manage/guides";
  }

  private void ensureStep(GuideRequest form) {
    if (form.getSteps() == null || form.getSteps().isEmpty())
      form.setSteps(new ArrayList<>(List.of(new GuideStep(1, "", ""))));
  }

  private void failure(ApiFailure e, BindingResult result) {
    if (e.getStatus() == 401 || e.getStatus() == 403 || e.getStatus() == 404) throw e;
    result.reject("api", e.getStatus() == 409 ? "This record has changed. Your changes have not been saved. Reload the latest version before trying again." : e.getMessage());
    e.getFieldErrors().forEach((field, message) -> result.rejectValue(field, "api", message));
  }
}
