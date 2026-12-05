package org.abduljaleel.frontend.service;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.abduljaleel.frontend.client.ApiClient;
import org.abduljaleel.frontend.client.ApiFailure;
import org.abduljaleel.frontend.dto.UserResponse;
import org.abduljaleel.frontend.dto.UserSummary;
import org.abduljaleel.frontend.model.Role;
import org.abduljaleel.frontend.security.FrontUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserNameServiceTest {
    @Mock ApiClient api;
    @InjectMocks UserNameService service;
    UUID currentId = UUID.randomUUID(), otherId = UUID.randomUUID();
    FrontUser current = new FrontUser(new UserResponse(currentId, "Alex", "Support",
            "support@campusdesk.test", Role.SUPPORT), "test-token", Instant.now().plusSeconds(900));

    @Test void usesCurrentIdentityAndLooksUpEachOtherIdOnce() {
        when(api.get(path(otherId), UserSummary.class, current))
                .thenReturn(new UserSummary(otherId, " Sam ", " Taylor "));
        var names = service.resolve(Arrays.asList(null, currentId, otherId, otherId), current);
        assertEquals("Alex Support", names.get(currentId));
        assertEquals("Sam Taylor", names.get(otherId));
        assertEquals(2, names.size());
        verify(api).get(path(otherId), UserSummary.class, current);
        verifyNoMoreInteractions(api);
    }

    @ParameterizedTest @ValueSource(ints = {403, 404})
    void unavailableNameKeepsFallback(int status) {
        when(api.get(path(otherId), UserSummary.class, current))
                .thenThrow(new ApiFailure(status, "Unavailable", Map.of()));
        assertEquals(fallback(otherId), service.resolve(List.of(otherId), current).get(otherId));
    }

    @Test void authOutageKeepsAllFallbacksAndStopsFurtherLookups() {
        UUID thirdId = UUID.randomUUID();
        when(api.get(path(otherId), UserSummary.class, current))
                .thenThrow(new ApiFailure(503, "Unavailable", Map.of()));
        var names = service.resolve(List.of(otherId, thirdId, currentId), current);
        assertEquals(fallback(otherId), names.get(otherId));
        assertEquals(fallback(thirdId), names.get(thirdId));
        assertEquals("Alex Support", names.get(currentId));
        verify(api).get(path(otherId), UserSummary.class, current);
        verifyNoMoreInteractions(api);
    }

    @Test void expiredTokenStillTriggersNormalLoginHandling() {
        when(api.get(path(otherId), UserSummary.class, current))
                .thenThrow(new ApiFailure(401, "Expired", Map.of()));
        assertEquals(401, assertThrows(ApiFailure.class,
                () -> service.resolve(List.of(otherId), current)).getStatus());
    }

    @Test void doesNotReuseNamesFromPreviousPageRequests() {
        when(api.get(path(otherId), UserSummary.class, current))
                .thenReturn(new UserSummary(otherId, "Sam", "Taylor"))
                .thenReturn(new UserSummary(otherId, "Samuel", "Taylor"));
        assertEquals("Sam Taylor", service.resolve(List.of(otherId), current).get(otherId));
        assertEquals("Samuel Taylor", service.resolve(List.of(otherId), current).get(otherId));
    }

    @Test void wrongIdOrBlankNameDoesNotReplaceFallback() {
        when(api.get(path(otherId), UserSummary.class, current))
                .thenReturn(new UserSummary(UUID.randomUUID(), "Wrong", "Person"))
                .thenReturn(new UserSummary(otherId, " ", null));
        assertEquals(fallback(otherId), service.resolve(List.of(otherId), current).get(otherId));
        assertEquals(fallback(otherId), service.resolve(List.of(otherId), current).get(otherId));
    }

    private String path(UUID id) { return "/api/v1/auth/users/" + id; }
    private String fallback(UUID id) { return "User " + id.toString().substring(0, 8); }
}
