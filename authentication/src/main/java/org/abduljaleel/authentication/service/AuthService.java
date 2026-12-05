package org.abduljaleel.authentication.service;

import lombok.RequiredArgsConstructor;
import org.abduljaleel.authentication.dto.*;
import org.abduljaleel.authentication.exception.EmailAlreadyExistsException;
import org.abduljaleel.authentication.model.Role;
import org.abduljaleel.authentication.model.User;
import org.abduljaleel.authentication.repository.UserRepository;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = request.getEmail()
                .strip()
                .toLowerCase(Locale.ROOT);

        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyExistsException();
        }

        checkPasswordLength(request.getPassword());

        User user = new User();
        user.setFirstName(request.getFirstName().strip());
        user.setLastName(request.getLastName().strip());
        user.setEmail(email);
        user.setPassword(
                passwordEncoder.encode(request.getPassword())
        );
        user.setRole(Role.LEARNER);

        return toResponse(userRepository.saveAndFlush(user));
    }

    public LoginResponse login(LoginRequest request) {
        checkPasswordLength(request.getPassword());

        Authentication authentication =
                authenticationManager.authenticate(
                        new UsernamePasswordAuthenticationToken(
                                request.getEmail()
                                        .strip()
                                        .toLowerCase(Locale.ROOT),
                                request.getPassword()
                        )
                );

        User user = findUser(authentication.getName());

        return new LoginResponse(
                jwtService.generateToken(user),
                "Bearer",
                jwtService.getExpiresInSeconds(),
                toResponse(user)
        );
    }

    @Transactional
    public UserResponse updateProfile(String email, ProfileRequest request) {
        User user = findUser(email);

        user.setFirstName(request.getFirstName().strip());
        user.setLastName(request.getLastName().strip());

        return toResponse(userRepository.saveAndFlush(user));
    }

    public UserResponse me(String email) {
        return toResponse(findUser(email));
    }

    private User findUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(
                        () -> new BadCredentialsException("Account not found")
                );
    }

    private void checkPasswordLength(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException(
                    "Password must not exceed 72 UTF-8 bytes."
            );
        }
    }

    private UserResponse toResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail(),
                user.getRole()
        );
    }
}