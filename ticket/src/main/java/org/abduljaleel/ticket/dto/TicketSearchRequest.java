package org.abduljaleel.ticket.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import org.abduljaleel.ticket.model.Category;
import org.abduljaleel.ticket.model.TicketStatus;

@Getter
@Setter
@NoArgsConstructor
public class TicketSearchRequest {

    @Size(max = 100, message = "Search must not exceed 100 characters.")
    private String q;
    private TicketStatus status;
    private Category category;
    @NotNull(message = "Page is required.")
    @Min(value = 0, message = "Page must not be negative.")
    private Integer page = 0;
    @NotNull(message = "Size is required.")
    @Min(value = 1, message = "Size must be at least 1.")
    @Max(value = 100, message = "Size must not exceed 100.")
    private Integer size = 20;
}
