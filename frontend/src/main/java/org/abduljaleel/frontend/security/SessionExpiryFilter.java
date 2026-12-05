package org.abduljaleel.frontend.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;

public class SessionExpiryFilter extends OncePerRequestFilter {
  protected void doFilterInternal(
      HttpServletRequest req, HttpServletResponse res, FilterChain chain)
      throws ServletException, IOException {
    var authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication != null
        && authentication.getPrincipal() instanceof FrontUser user
        && !Instant.now().isBefore(user.getExpiresAt())) {
      if (req.getSession(false) != null) req.getSession(false).invalidate();
      SecurityContextHolder.clearContext();
      String path = req.getServletPath();
      if (path.startsWith("/tickets")
          || path.startsWith("/manage")
          || path.startsWith("/profile")) {
        res.sendRedirect("/login?expired");
        return;
      }
    }
    chain.doFilter(req, res);
  }
}
