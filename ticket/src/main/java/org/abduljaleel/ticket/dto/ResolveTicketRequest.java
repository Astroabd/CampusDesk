package org.abduljaleel.ticket.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
public class ResolveTicketRequest {

    @NotBlank(message = "Resolution is required.")
    @Size(max = 10000, message = "Resolution must not exceed 10000 characters.")
    private String resolution;
    @NotNull(message = "Ticket version is required.")
    @PositiveOrZero(message = "Ticket version must not be negative.")
    private Long version;
}