package org.abduljaleel.knowledge.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

@Document(collection = "guides")
@Getter
@Setter
@NoArgsConstructor
public class Guide {
    @Id
    private String id;
    private String authorId;
    private String title;
    private String summary;
    private Category category;
    private GuideStatus status;
    private List<GuideStep> steps;
    private Instant createdAt;
    private Instant updatedAt;
    @Version
    private Long version;
}
