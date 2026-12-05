package org.abduljaleel.frontend.controller;

import jakarta.servlet.http.*;
import org.abduljaleel.frontend.client.ApiFailure;
import org.abduljaleel.frontend.security.FrontUser;
import org.abduljaleel.frontend.model.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;

@ControllerAdvice
public class ViewAdvice {
  @Value("${app.contact-email:}")
  private String contactEmail;

  @Value("${app.controller-name:CampusDesk student project}")
  private String controllerName;

  @ModelAttribute("controllerName")
  public String controllerName() {
    return controllerName;
  }

  @ModelAttribute("currentUser")
  public FrontUser currentUser(Authentication auth) {
    return auth != null && auth.getPrincipal() instanceof FrontUser user ? user : null;
  }

  @ModelAttribute("categories")
  public Category[] categories() {
    return Category.values();
  }

  @ModelAttribute("statuses")
  public TicketStatus[] statuses() {
    return TicketStatus.values();
  }

  @ModelAttribute("contactEmail")
  public String contactEmail() {
    return contactEmail;
  }

  @ModelAttribute("requestPath")
  public String requestPath(HttpServletRequest r) {
    return r.getServletPath();
  }

  @ExceptionHandler({org.springframework.web.bind.MethodArgumentNotValidException.class,
      org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class,
      org.springframework.beans.InvalidPropertyException.class})
  public ModelAndView invalidRequest(Exception e, HttpServletRequest req, HttpServletResponse res) {
    return apiFailure(new ApiFailure(400, "Check the supplied fields and filters, then try again.", java.util.Map.of()), req, res);
  }

  @ExceptionHandler(ApiFailure.class)
  public ModelAndView apiFailure(ApiFailure e, HttpServletRequest req, HttpServletResponse res) {
    if (e.getStatus() == 401) {
      if (req.getSession(false) != null) req.getSession(false).invalidate();
      SecurityContextHolder.clearContext();
      return new ModelAndView("redirect:/login?expired");
    }
    res.setStatus(e.getStatus());
    ModelAndView view = new ModelAndView("error");
    String path = req.getServletPath();
    String message = e.getMessage();
    if (e.getStatus() == 503) message = path.startsWith("/tickets")
        ? "Tickets are temporarily unavailable. You can still browse published guides."
        : (path.startsWith("/guides") || path.startsWith("/manage"))
            ? "Guides are temporarily unavailable. You can still create and follow your support requests."
            : "Account information is temporarily unavailable. You can still browse published guides.";
    if (e.getStatus() == 403 || e.getStatus() == 404)
      message = "This page is not available. It may have been removed, or you may not have permission to view it.";
    if (e.getStatus() == 409) message = "This record has changed or its status no longer allows this action. Your changes have not been saved. Reload the latest record before trying again.";
    view.addObject("errorMessage", message);
    view.addObject("errorStatus", e.getStatus());
    view.addObject(
        "currentUser", currentUser(SecurityContextHolder.getContext().getAuthentication()));
    view.addObject("requestPath", req.getServletPath());
    view.addObject("contactEmail", contactEmail);
    return view;
  }
}
