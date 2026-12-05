package org.abduljaleel.authentication.service;

import org.abduljaleel.authentication.dto.LoginRequest;
import org.abduljaleel.authentication.dto.LoginResponse;
import org.abduljaleel.authentication.dto.RegisterRequest;
import org.abduljaleel.authentication.dto.UserResponse;
import org.abduljaleel.authentication.exception.EmailAlreadyExistsException;
import org.abduljaleel.authentication.model.Role;
import org.abduljaleel.authentication.model.User;
import org.abduljaleel.authentication.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthService authService;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(UUID.randomUUID());
        user.setFirstName("Sam");
        user.setLastName("Taylor");
        user.setEmail("sam@campusdesk.test");
        user.setPassword("encoded-password");
        user.setRole(Role.LEARNER);
    }

    @Test
    void registerReturnsTheCreatedUser() {
        RegisterRequest request = new RegisterRequest(
                "Sam", "Taylor", user.getEmail(), "CampusDesk2026!");

        when(passwordEncoder.encode(request.getPassword()))
                .thenReturn("encoded-password");

        when(userRepository.saveAndFlush(any(User.class)))
                .thenReturn(user);

        UserResponse response = authService.register(request);

        assertEquals(user.getId(), response.getId());
        assertEquals(user.getEmail(), response.getEmail());
        assertEquals(Role.LEARNER, response.getRole());

        verify(passwordEncoder).encode(request.getPassword());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(captor.capture());

        assertEquals(request.getEmail(), captor.getValue().getEmail());
        assertEquals("encoded-password", captor.getValue().getPassword());
        assertEquals(Role.LEARNER, captor.getValue().getRole());
    }

    @Test
    void registerRejectsAnExistingEmail() {
        RegisterRequest request = new RegisterRequest(
                "Sam", "Taylor", user.getEmail(), "CampusDesk2026!");

        when(userRepository.existsByEmail(user.getEmail()))
                .thenReturn(true);

        EmailAlreadyExistsException exception = assertThrows(
                EmailAlreadyExistsException.class,
                () -> authService.register(request)
        );

        assertEquals(
                "An account already exists with this email address.",
                exception.getMessage()
        );

        verify(userRepository, never()).saveAndFlush(any(User.class));
    }

    @Test
    void registerRejectsAPasswordAboveTheBcryptLimit() {
        RegisterRequest request = new RegisterRequest(
                "Sam", "Taylor", user.getEmail(), "a".repeat(73));

        assertThrows(
                IllegalArgumentException.class,
                () -> authService.register(request)
        );

        verify(userRepository, never()).saveAndFlush(any(User.class));
    }

    @Test
    void loginReturnsAToken() {
        Authentication authentication = mock(Authentication.class);

        when(authenticationManager.authenticate(any(Authentication.class)))
                .thenReturn(authentication);

        when(authentication.getName()).thenReturn(user.getEmail());

        when(userRepository.findByEmail(user.getEmail()))
                .thenReturn(Optional.of(user));

        when(jwtService.generateToken(user)).thenReturn("test-token");
        when(jwtService.getExpiresInSeconds()).thenReturn(900L);

        LoginResponse response = authService.login(
                new LoginRequest(user.getEmail(), "CampusDesk2026!"));

        assertEquals("test-token", response.getAccessToken());
        assertEquals("Bearer", response.getTokenType());
        assertEquals(900, response.getExpiresIn());
        assertEquals(user.getId(), response.getUser().getId());
    }

    @Test
    void loginRejectsIncorrectCredentials() {
        when(authenticationManager.authenticate(any(Authentication.class)))
                .thenThrow(new BadCredentialsException("Incorrect credentials"));

        assertThrows(
                BadCredentialsException.class,
                () -> authService.login(
                        new LoginRequest(user.getEmail(), "WrongPassword2026!"))
        );

        verifyNoInteractions(jwtService);
    }

    @Test
    void meReturnsTheExistingUser() {
        when(userRepository.findByEmail(user.getEmail()))
                .thenReturn(Optional.of(user));

        UserResponse response = authService.me(user.getEmail());

        assertEquals(user.getId(), response.getId());
        assertEquals(user.getEmail(), response.getEmail());
    }

    @Test
    void meRejectsAnUnknownUser() {
        when(userRepository.findByEmail(user.getEmail()))
                .thenReturn(Optional.empty());

        assertThrows(
                BadCredentialsException.class,
                () -> authService.me(user.getEmail())
        );
    }
}