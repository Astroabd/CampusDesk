package org.abduljaleel.authentication.service;

import org.abduljaleel.authentication.model.Role;
import org.abduljaleel.authentication.model.User;
import org.abduljaleel.authentication.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CustomUserDetailsService userDetailsService;

    @Test
    void loadUserReturnsTheIdentityAndAuthority() {
        User user = new User();
        user.setEmail("sam@campusdesk.test");
        user.setPassword("encoded-password");
        user.setRole(Role.SUPPORT);

        when(userRepository.findByEmail(user.getEmail()))
                .thenReturn(Optional.of(user));

        UserDetails result = userDetailsService.loadUserByUsername(
                " SAM@CAMPUSDESK.TEST ");

        assertEquals(user.getEmail(), result.getUsername());
        assertEquals(user.getPassword(), result.getPassword());

        assertTrue(result.getAuthorities().stream()
                .anyMatch(authority ->
                        "ROLE_SUPPORT".equals(authority.getAuthority())));
    }

    @Test
    void loadUserRejectsAnUnknownEmail() {
        when(userRepository.findByEmail("unknown@campusdesk.test"))
                .thenReturn(Optional.empty());

        assertThrows(
                UsernameNotFoundException.class,
                () -> userDetailsService.loadUserByUsername(
                        "unknown@campusdesk.test")
        );
    }
}