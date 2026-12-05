package org.abduljaleel.knowledge.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.abduljaleel.knowledge.model.Category;
import org.abduljaleel.knowledge.model.GuideStatus;
import org.abduljaleel.knowledge.model.GuideStep;

import java.time.Instant;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class GuideResponse {
    private String id;
    private String authorId;
    private String title;
    private String summary;
    private Category category;
    private GuideStatus status;
    private List<GuideStep> steps;
    private Instant createdAt;
    private Instant updatedAt;
    private Long version;
}
