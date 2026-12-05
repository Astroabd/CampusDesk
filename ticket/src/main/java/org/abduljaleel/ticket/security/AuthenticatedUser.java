package org.abduljaleel.ticket.security;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.abduljaleel.ticket.model.Role;
import java.util.UUID;

@Getter
@AllArgsConstructor
public class AuthenticatedUser {
    private final UUID id;
    private final String email;
    private final Role role;
}