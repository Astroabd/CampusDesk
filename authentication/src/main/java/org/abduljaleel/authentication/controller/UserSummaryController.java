package org.abduljaleel.authentication.controller;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.abduljaleel.authentication.dto.UserSummary;
import org.abduljaleel.authentication.service.UserSummaryService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/auth/users")
public class UserSummaryController {
    private final UserSummaryService userSummaryService;

    @GetMapping("/{id}")
    public UserSummary get(@PathVariable UUID id, @AuthenticationPrincipal UserDetails currentUser) {
        return userSummaryService.get(id, currentUser.getUsername());
    }
}
