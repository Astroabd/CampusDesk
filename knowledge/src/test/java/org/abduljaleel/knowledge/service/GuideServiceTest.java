package org.abduljaleel.knowledge.service;

import org.abduljaleel.knowledge.dto.*;
import org.abduljaleel.knowledge.exception.GuideNotFoundException;
import org.abduljaleel.knowledge.exception.GuideVersionConflictException;
import org.abduljaleel.knowledge.exception.InvalidGuideStatusException;
import org.abduljaleel.knowledge.model.*;
import org.abduljaleel.knowledge.repository.GuideRepository;
import org.abduljaleel.knowledge.security.AuthenticatedUser;
import org.abduljaleel.knowledge.service.GuideService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GuideServiceTest {
    @Mock private GuideRepository guides;
    @Mock private MongoTemplate mongo;
    @InjectMocks private GuideService service;

    private final UUID id = UUID.randomUUID();
    private final AuthenticatedUser support = new AuthenticatedUser(UUID.randomUUID(), "support@test.fr", Role.SUPPORT);
    private final AuthenticatedUser learner = new AuthenticatedUser(UUID.randomUUID(), "learner@test.fr", Role.LEARNER);
    private Guide guide;

    @BeforeEach
    void setUp() {
        guide = new Guide();
        guide.setId(id.toString());
        guide.setAuthorId(support.getId().toString());
        guide.setTitle("Wi-Fi setup");
        guide.setSummary("Connect to campus Wi-Fi.");
        guide.setCategory(Category.NETWORK);
        guide.setStatus(GuideStatus.DRAFT);
        guide.setVersion(0L);
        guide.setSteps(List.of(new GuideStep(1, "Open settings", "Choose Wi-Fi.")));
        guide.setCreatedAt(Instant.now());
        guide.setUpdatedAt(guide.getCreatedAt());
    }

    @Test
    void creationMakesADraftWithItsAuthorAndOrderedSteps() {
        when(guides.save(any(Guide.class))).thenAnswer(invocation -> {
            Guide saved = invocation.getArgument(0);
            saved.setVersion(0L);
            return saved;
        });
        GuideResponse result = service.create(createRequest(), support);
        assertEquals(GuideStatus.DRAFT, result.getStatus());
        assertEquals(support.getId().toString(), result.getAuthorId());
        assertEquals("Wi-Fi setup", result.getTitle());
        assertEquals(1, result.getSteps().get(0).getPosition());
        assertEquals("Open settings", result.getSteps().get(0).getTitle());
        assertNotNull(result.getCreatedAt());
        assertNotNull(result.getId());
    }

    @Test
    void learnerAndAnonymousUserCannotCreate() {
        assertThrows(AccessDeniedException.class, () -> service.create(createRequest(), learner));
        assertThrows(AccessDeniedException.class, () -> service.create(createRequest(), null));
        verifyNoInteractions(guides);
    }

    @Test
    void publicCanReadPublishedGuide() {
        guide.setStatus(GuideStatus.PUBLISHED);
        when(guides.findById(id.toString())).thenReturn(Optional.of(guide));
        assertEquals(id.toString(), service.get(id, null).getId());
        assertEquals(GuideStatus.PUBLISHED, service.get(id, learner).getStatus());
    }

    @Test
    void draftIsVisibleOnlyToSupport() {
        when(guides.findById(id.toString())).thenReturn(Optional.of(guide));
        assertThrows(GuideNotFoundException.class, () -> service.get(id, null));
        assertThrows(GuideNotFoundException.class, () -> service.get(id, learner));
        assertEquals(GuideStatus.DRAFT, service.get(id, support).getStatus());
    }

    @Test
    void unknownGuideReturnsNotFound() {
        when(guides.findById(id.toString())).thenReturn(Optional.empty());
        assertThrows(GuideNotFoundException.class, () -> service.get(id, support));
    }

    @Test
    void supportCanEditADraftWithoutChangingItsAuthor() {
        when(guides.findById(id.toString())).thenReturn(Optional.of(guide));
        when(guides.save(guide)).thenReturn(guide);
        GuideResponse result = service.update(id, updateRequest(0L), support);
        assertEquals("Updated guide", result.getTitle());
        assertEquals(support.getId().toString(), result.getAuthorId());
        assertEquals(GuideStatus.DRAFT, result.getStatus());
        verify(guides).save(guide);
    }

    @Test
    void publishedGuideMustBeUnpublishedBeforeEditing() {
        guide.setStatus(GuideStatus.PUBLISHED);
        when(guides.findById(id.toString())).thenReturn(Optional.of(guide));
        assertThrows(InvalidGuideStatusException.class, () -> service.update(id, updateRequest(0L), support));
        verify(guides, never()).save(any());
    }

    @Test
    void staleVersionRejectsAnEdit() {
        guide.setVersion(2L);
        when(guides.findById(id.toString())).thenReturn(Optional.of(guide));
        assertThrows(GuideVersionConflictException.class, () -> service.update(id, updateRequest(0L), support));
        verify(guides, never()).save(any());
    }

    @Test
    void publishAndUnpublishChangeVisibility() {
        when(guides.findById(id.toString())).thenReturn(Optional.of(guide));
        when(guides.save(guide)).thenReturn(guide);
        assertEquals(GuideStatus.PUBLISHED, service.publish(id, version(0L), support).getStatus());
        assertEquals(GuideStatus.DRAFT, service.unpublish(id, version(0L), support).getStatus());
    }

    @Test
    void publishingTwiceIsRejected() {
        guide.setStatus(GuideStatus.PUBLISHED);
        when(guides.findById(id.toString())).thenReturn(Optional.of(guide));
        assertThrows(InvalidGuideStatusException.class,
                () -> service.publish(id, version(0L), support));
    }

    @Test
    void supportCanDeleteADraft() {
        when(guides.findById(id.toString())).thenReturn(Optional.of(guide));
        service.delete(id, version(0L), support);
        verify(guides).delete(guide);
    }

    @Test
    void publishedGuideCannotBeDeleted() {
        guide.setStatus(GuideStatus.PUBLISHED);
        when(guides.findById(id.toString())).thenReturn(Optional.of(guide));
        assertThrows(InvalidGuideStatusException.class,
                () -> service.delete(id, version(0L), support));
        verify(guides, never()).delete(any(Guide.class));
    }

    private VersionRequest version(long value) {
        VersionRequest request = new VersionRequest();
        request.setVersion(value);
        return request;
    }

    private CreateGuideRequest createRequest() {
        CreateGuideRequest request = new CreateGuideRequest();
        request.setTitle(" Wi-Fi setup ");
        request.setSummary(" Connect to campus Wi-Fi. ");
        request.setCategory(Category.NETWORK);
        request.setSteps(List.of(step()));
        return request;
    }

    private UpdateGuideRequest updateRequest(Long version) {
        UpdateGuideRequest request = new UpdateGuideRequest();
        request.setTitle("Updated guide");
        request.setSummary("Updated summary.");
        request.setCategory(Category.NETWORK);
        request.setSteps(List.of(step()));
        request.setVersion(version);
        return request;
    }

    private GuideStepRequest step() {
        GuideStepRequest request = new GuideStepRequest();
        request.setTitle(" Open settings ");
        request.setInstructions(" Choose Wi-Fi. ");
        return request;
    }
}
