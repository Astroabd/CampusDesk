package org.abduljaleel.knowledge.controller;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.abduljaleel.knowledge.dto.*;
import org.abduljaleel.knowledge.security.AuthenticatedUser;
import org.abduljaleel.knowledge.service.GuideService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/guides")
@RequiredArgsConstructor
public class GuideController {
    private final GuideService guideService;

    @GetMapping
    public GuidePageResponse list(@Valid @ModelAttribute GuideSearchRequest request,
                                   @AuthenticationPrincipal AuthenticatedUser user) {
        return guideService.list(request, user);
    }

    @GetMapping("/{id}")
    public GuideResponse get(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser user) {
        return guideService.get(id, user);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @SecurityRequirement(name = "bearerAuth")
    public GuideResponse create(@Valid @RequestBody CreateGuideRequest request,
                                 @AuthenticationPrincipal AuthenticatedUser user) {
        return guideService.create(request, user);
    }

    @PutMapping("/{id}")
    @SecurityRequirement(name = "bearerAuth")
    public GuideResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateGuideRequest request,
                                 @AuthenticationPrincipal AuthenticatedUser user) {
        return guideService.update(id, request, user);
    }

    @PostMapping("/{id}/publish")
    @SecurityRequirement(name = "bearerAuth")
    public GuideResponse publish(@PathVariable UUID id, @Valid @RequestBody VersionRequest request,
                                  @AuthenticationPrincipal AuthenticatedUser user) {
        return guideService.publish(id, request, user);
    }

    @PostMapping("/{id}/unpublish")
    @SecurityRequirement(name = "bearerAuth")
    public GuideResponse unpublish(@PathVariable UUID id, @Valid @RequestBody VersionRequest request,
                                    @AuthenticationPrincipal AuthenticatedUser user) {
        return guideService.unpublish(id, request, user);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @SecurityRequirement(name = "bearerAuth")
    public void delete(@PathVariable UUID id, @Valid @RequestBody VersionRequest request,
                       @AuthenticationPrincipal AuthenticatedUser user) {
        guideService.delete(id, request, user);
    }
}
