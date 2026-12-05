package org.abduljaleel.ticket.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TicketPageResponse {
    private List<TicketResponse> content;
    private int page;
    private int size;
    private long totalElements;
    private int totalPages;
}