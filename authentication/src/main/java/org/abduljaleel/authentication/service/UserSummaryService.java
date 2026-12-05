package org.abduljaleel.authentication.service;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.abduljaleel.authentication.dto.UserSummary;
import org.abduljaleel.authentication.model.Role;
import org.abduljaleel.authentication.model.User;
import org.abduljaleel.authentication.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserSummaryService {
    private final UserRepository userRepository;

    public UserSummary get(UUID id, String currentEmail) {
        User current = userRepository.findByEmail(currentEmail)
                .orElseThrow(() -> new BadCredentialsException("Account not found"));
        User target = userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        // Support sees requesters; learners see themselves and Support staff.
        if (current.getRole() != Role.SUPPORT
                && !current.getId().equals(target.getId())
                && target.getRole() != Role.SUPPORT) {
            throw new AccessDeniedException("You cannot view another learner's name.");
        }
        return new UserSummary(target.getId(), target.getFirstName(), target.getLastName());
    }
}
