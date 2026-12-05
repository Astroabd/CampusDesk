package org.abduljaleel.frontend.service;

import lombok.RequiredArgsConstructor;
import org.abduljaleel.frontend.client.ApiClient;
import org.abduljaleel.frontend.client.ApiFailure;
import org.abduljaleel.frontend.dto.UserSummary;
import org.abduljaleel.frontend.security.FrontUser;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
@RequiredArgsConstructor
public class UserNameService {
    private final ApiClient api;

    public Map<UUID, String> resolve(Collection<UUID> ids, FrontUser currentUser) {
        Map<UUID, String> names = new LinkedHashMap<>();
        for (UUID id : ids) {
            if (id != null) names.putIfAbsent(id, "User " + id.toString().substring(0, 8));
        }

        if (names.containsKey(currentUser.getId())) {
            names.put(currentUser.getId(), currentUser.getName());
        }
        for (UUID id : names.keySet()) {
            if (id.equals(currentUser.getId())) continue;
            try {
                UserSummary user = api.get("/api/v1/auth/users/" + id, UserSummary.class, currentUser);
                if (user != null && id.equals(user.getId())) {
                    String name = (Objects.toString(user.getFirstName(), "").strip() + " "
                            + Objects.toString(user.getLastName(), "").strip()).strip();
                    if (!name.isBlank()) names.put(id, name);
                }
            } catch (ApiFailure e) {
                if (e.getStatus() == 503) break;
                // Missing/deleted accounts or denied lookups keep the ID fallback.
                if (e.getStatus() != 404 && e.getStatus() != 403) throw e;
            }
        }
        return names;
    }
}
