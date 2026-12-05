package org.abduljaleel.frontend.controller;

import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.abduljaleel.frontend.client.*;
import org.abduljaleel.frontend.security.FrontUser;
import org.abduljaleel.frontend.dto.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
public class SiteController {
  private final ApiClient api;
  private final org.springframework.security.web.authentication.session.SessionAuthenticationStrategy loginSessionStrategy;

  @GetMapping("/")
  public String home() {
    return "redirect:/guides";
  }

  @GetMapping("/login")
  public String login(Model model) {
    model.addAttribute("loginRequest", new LoginRequest());
    return "login";
  }

  @PostMapping("/login")
  public String login(
      @Valid @ModelAttribute LoginRequest loginRequest,
      BindingResult result,
      HttpServletRequest request,
      HttpServletResponse response) {
    if (result.hasErrors()) return "login";
    try {
      LoginResponse login =
          api.send(HttpMethod.POST, "/api/v1/auth/login", loginRequest, LoginResponse.class, null);
      FrontUser user =
          new FrontUser(
              login.getUser(),
              login.getAccessToken(),
              Instant.now().plusSeconds(login.getExpiresIn()));
      request.getSession(true);
      var context = SecurityContextHolder.createEmptyContext();
      context.setAuthentication(
          new UsernamePasswordAuthenticationToken(
              user,
              null,
              List.of(new SimpleGrantedAuthority("ROLE_" + user.getUser().getRole().name()))));
      loginSessionStrategy.onAuthentication(context.getAuthentication(), request, response);
      SecurityContextHolder.setContext(context);
      new HttpSessionSecurityContextRepository().saveContext(context, request, response);
      return "redirect:/tickets";
    } catch (ApiFailure e) {
      result.reject(
          "login",
          e.getStatus() == 401 ? "The email address or password is incorrect." : e.getMessage());
      return "login";
    }
  }

  @GetMapping("/register")
  public String register(Model model) {
    model.addAttribute("registerRequest", new RegisterRequest());
    return "register";
  }

  @PostMapping("/register")
  public String register(
      @Valid @ModelAttribute RegisterRequest registerRequest,
      BindingResult result,
      RedirectAttributes flash) {
    if (result.hasErrors()) return "register";
    try {
      api.send(HttpMethod.POST, "/api/v1/auth/register", registerRequest, UserResponse.class, null);
      flash.addFlashAttribute("accountCreated", true);
      return "redirect:/register/success";
    } catch (ApiFailure e) {
      if (e.getStatus() == 409) result.rejectValue("email", "duplicate", e.getMessage());
      else result.reject("api", e.getMessage());
      return "register";
    }
  }

  @GetMapping("/register/success")
  public String registered(Model model) {
    return model.containsAttribute("accountCreated") ? "register-success" : "redirect:/register";
  }

  @GetMapping("/profile")
  public String profile(@AuthenticationPrincipal FrontUser user, Model model) {
    UserResponse fresh = api.get("/api/v1/auth/me", UserResponse.class, user);
    user.setUser(fresh);
    model.addAttribute(
        "profileRequest", new ProfileRequest(fresh.getFirstName(), fresh.getLastName()));
    return "profile";
  }

  @PostMapping("/profile")
  public String profile(
      @AuthenticationPrincipal FrontUser user,
      @Valid @ModelAttribute ProfileRequest profileRequest,
      BindingResult result,
      RedirectAttributes flash) {
    if (result.hasErrors()) return "profile";
    try {
      user.setUser(
          api.send(HttpMethod.PUT, "/api/v1/auth/me", profileRequest, UserResponse.class, user));
      flash.addFlashAttribute("success", "Name updated.");
      return "redirect:/profile";
    } catch (ApiFailure e) {
      if (e.getStatus() == 401) throw e;
      result.reject("api", e.getMessage());
      return "profile";
    }
  }

  @GetMapping("/privacy")
  public String privacy() {
    return "privacy";
  }

  @GetMapping("/accessibility")
  public String accessibility() {
    return "accessibility";
  }

  @GetMapping("/legal")
  public String legal() {
    return "legal";
  }
}
