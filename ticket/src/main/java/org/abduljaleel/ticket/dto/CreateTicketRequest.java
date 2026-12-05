package org.abduljaleel.ticket.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import org.abduljaleel.ticket.model.Category;

@Getter
@Setter
@NoArgsConstructor
public class CreateTicketRequest {

    @NotBlank(message = "Title is required.")
    @Size(max = 200, message = "Title must not exceed 200 characters.")
    private String title;
    @NotBlank(message = "Description is required.")
    @Size(max = 10000, message = "Description must not exceed 10000 characters.")
    private String description;
    @NotNull(message = "Category is required.")
    private Category category;
}