package org.abduljaleel.knowledge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class GuideStepRequest {
    @NotBlank(message = "Step title is required.")
    @Size(max = 200, message = "Step title must not exceed 200 characters.")
    private String title;
    @NotBlank(message = "Step instructions are required.")
    @Size(max = 5000, message = "Step instructions must not exceed 5000 characters.")
    private String instructions;
}
