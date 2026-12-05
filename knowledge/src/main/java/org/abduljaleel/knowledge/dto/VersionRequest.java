package org.abduljaleel.knowledge.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class VersionRequest {

    @NotNull(message = "Guide version is required.")
    @PositiveOrZero(message = "Guide version must not be negative.")
    private Long version;
}
