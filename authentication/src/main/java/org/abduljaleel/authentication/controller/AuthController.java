package org.abduljaleel.authentication.controller;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.abduljaleel.authentication.dto.*;
import org.abduljaleel.authentication.service.AuthService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(
            @Valid @RequestBody RegisterRequest request) {

        return authService.register(request);
    }

    @PostMapping("/login")
    public LoginResponse login(
            @Valid @RequestBody LoginRequest request) {

        return authService.login(request);
    }

    @GetMapping("/me")
    @SecurityRequirement(name = "bearerAuth")
    public UserResponse me(
            @AuthenticationPrincipal UserDetails userDetails) {

        return authService.me(userDetails.getUsername());
    }

    @PutMapping("/me")
    @SecurityRequirement(name = "bearerAuth")
    public UserResponse updateProfile(@AuthenticationPrincipal UserDetails userDetails,
                                      @Valid @RequestBody ProfileRequest request) {
        return authService.updateProfile(userDetails.getUsername(), request);
    }
}