package org.abduljaleel.knowledge.security;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.abduljaleel.knowledge.model.Role;

import java.util.UUID;

@Getter
@AllArgsConstructor
public class AuthenticatedUser {
    private final UUID id;
    private final String email;
    private final Role role;
}
