package org.abduljaleel.knowledge.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.abduljaleel.knowledge.model.Category;
import org.abduljaleel.knowledge.model.GuideStatus;

@Getter
@Setter
@NoArgsConstructor
public class GuideSearchRequest {
    @Size(max = 100, message = "Search must not exceed 100 characters.")
    private String q;
    private Category category;
    private GuideStatus status;
    @NotNull
    @Min(value = 0, message = "Page must not be negative.")
    private Integer page = 0;
    @NotNull
    @Min(value = 1, message = "Size must be at least 1.")
    @Max(value = 100, message = "Size must not exceed 100.")
    private Integer size = 20;
}
