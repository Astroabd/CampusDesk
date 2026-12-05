package org.abduljaleel.knowledge.service;

import lombok.RequiredArgsConstructor;
import org.abduljaleel.knowledge.dto.*;
import org.abduljaleel.knowledge.exception.GuideNotFoundException;
import org.abduljaleel.knowledge.exception.GuideVersionConflictException;
import org.abduljaleel.knowledge.exception.InvalidGuideStatusException;
import org.abduljaleel.knowledge.model.Guide;
import org.abduljaleel.knowledge.model.GuideStatus;
import org.abduljaleel.knowledge.model.GuideStep;
import org.abduljaleel.knowledge.model.Role;
import org.abduljaleel.knowledge.repository.GuideRepository;
import org.abduljaleel.knowledge.security.AuthenticatedUser;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class GuideService {
    private final GuideRepository guides;
    private final MongoTemplate mongo;

    public GuidePageResponse list(GuideSearchRequest request, AuthenticatedUser user) {
        GuideStatus status = isSupport(user) ? request.getStatus() : GuideStatus.PUBLISHED;
        Query query = new Query();
        if (status != null) {
            query.addCriteria(Criteria.where("status").is(status));
        }
        if (request.getCategory() != null) {
            query.addCriteria(Criteria.where("category").is(request.getCategory()));
        }
        if (request.getQ() != null && !request.getQ().isBlank()) {
            query.addCriteria(Criteria.where("title").regex(Pattern.quote(request.getQ().strip()), "i"));
        }
        var pageable = PageRequest.of(request.getPage(), request.getSize(),
                Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.asc("id")));
        long total = mongo.count(query, Guide.class);
        List<Guide> results = mongo.find(query.with(pageable), Guide.class);
        var page = new PageImpl<>(results, pageable, total);
        return new GuidePageResponse(results.stream().map(this::toResponse).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }

    public GuideResponse get(UUID id, AuthenticatedUser user) {
        Guide guide = findGuide(id);
        if (guide.getStatus() != GuideStatus.PUBLISHED && !isSupport(user)) {
            throw new GuideNotFoundException();
        }
        return toResponse(guide);
    }

    public GuideResponse create(CreateGuideRequest request, AuthenticatedUser user) {
        requireSupport(user);
        Guide guide = new Guide();
        guide.setId(UUID.randomUUID().toString());
        guide.setAuthorId(user.getId().toString());
        guide.setTitle(request.getTitle().strip());
        guide.setSummary(request.getSummary().strip());
        guide.setCategory(request.getCategory());
        guide.setSteps(toSteps(request.getSteps()));
        guide.setStatus(GuideStatus.DRAFT);
        Instant now = Instant.now();
        guide.setCreatedAt(now);
        guide.setUpdatedAt(now);
        return toResponse(guides.save(guide));
    }

    public GuideResponse update(UUID id, UpdateGuideRequest request, AuthenticatedUser user) {
        requireSupport(user);
        Guide guide = findGuide(id);
        checkVersion(guide, request.getVersion());
        if (guide.getStatus() != GuideStatus.DRAFT) {
            throw new InvalidGuideStatusException("Unpublish the guide before editing it.");
        }
        guide.setTitle(request.getTitle().strip());
        guide.setSummary(request.getSummary().strip());
        guide.setCategory(request.getCategory());
        guide.setSteps(toSteps(request.getSteps()));
        guide.setUpdatedAt(Instant.now());
        return toResponse(guides.save(guide));
    }

    public GuideResponse publish(UUID id, VersionRequest request, AuthenticatedUser user) {
        return changeStatus(id, request, user, GuideStatus.DRAFT, GuideStatus.PUBLISHED);
    }

    public GuideResponse unpublish(UUID id, VersionRequest request, AuthenticatedUser user) {
        return changeStatus(id, request, user, GuideStatus.PUBLISHED, GuideStatus.DRAFT);
    }

    public void delete(UUID id, VersionRequest request, AuthenticatedUser user) {
        requireSupport(user);
        Guide guide = findGuide(id);
        checkVersion(guide, request.getVersion());
        if (guide.getStatus() != GuideStatus.DRAFT) {
            throw new InvalidGuideStatusException("Unpublish the guide before deleting it.");
        }
        guides.delete(guide);
    }

    private GuideResponse changeStatus(UUID id, VersionRequest request, AuthenticatedUser user,
                                      GuideStatus expected, GuideStatus next) {
        requireSupport(user);
        Guide guide = findGuide(id);
        checkVersion(guide, request.getVersion());
        if (guide.getStatus() != expected) {
            throw new InvalidGuideStatusException("The guide is already " + next.name().toLowerCase() + ".");
        }
        guide.setStatus(next);
        guide.setUpdatedAt(Instant.now());
        return toResponse(guides.save(guide));
    }

    private Guide findGuide(UUID id) {
        return guides.findById(id.toString()).orElseThrow(GuideNotFoundException::new);
    }

    private boolean isSupport(AuthenticatedUser user) {
        return user != null && user.getRole() == Role.SUPPORT;
    }

    private void requireSupport(AuthenticatedUser user) {
        if (!isSupport(user)) {
            throw new AccessDeniedException("Only support members can manage guides.");
        }
    }

    private void checkVersion(Guide guide, Long version) {
        if (!Objects.equals(guide.getVersion(), version)) {
            throw new GuideVersionConflictException();
        }
    }

    private List<GuideStep> toSteps(List<GuideStepRequest> requests) {
        List<GuideStep> steps = new ArrayList<>();
        for (int i = 0; i < requests.size(); i++) {
            GuideStepRequest request = requests.get(i);
            steps.add(new GuideStep(i + 1, request.getTitle().strip(), request.getInstructions().strip()));
        }
        return steps;
    }

    private GuideResponse toResponse(Guide guide) {
        return new GuideResponse(guide.getId(), guide.getAuthorId(), guide.getTitle(), guide.getSummary(),
                guide.getCategory(), guide.getStatus(), guide.getSteps(), guide.getCreatedAt(),
                guide.getUpdatedAt(), guide.getVersion());
    }
}
