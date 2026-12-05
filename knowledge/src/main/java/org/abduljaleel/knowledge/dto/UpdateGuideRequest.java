package org.abduljaleel.knowledge.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.abduljaleel.knowledge.model.Category;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class UpdateGuideRequest {

    @NotBlank(message = "Title is required.")
    @Size(max = 200, message = "Title must not exceed 200 characters.")
    private String title;
    @NotBlank(message = "Summary is required.")
    @Size(max = 2000, message = "Summary must not exceed 2000 characters.")
    private String summary;
    @NotNull(message = "Category is required.")
    private Category category;
    @NotEmpty(message = "At least one step is required.")
    @Size(max = 30, message = "A guide must not contain more than 30 steps.")
    private List<@NotNull @Valid GuideStepRequest> steps;

    @NotNull(message = "Guide version is required.")
    @PositiveOrZero(message = "Guide version must not be negative.")
    private Long version;
}
