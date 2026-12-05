package org.abduljaleel.ticket.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
public class VersionRequest {

    @NotNull(message = "Ticket version is required.")
    @PositiveOrZero(message = "Ticket version must not be negative.")
    private Long version;
}