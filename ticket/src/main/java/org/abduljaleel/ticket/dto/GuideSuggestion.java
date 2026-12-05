package org.abduljaleel.ticket.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.abduljaleel.ticket.model.Category;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class GuideSuggestion {
    private String id;
    private String title;
    private String summary;
    private Category category;
    private String status;
}