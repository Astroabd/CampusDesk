package org.abduljaleel.ticket.client;

import org.abduljaleel.ticket.dto.GuideSuggestionPage;
import org.abduljaleel.ticket.model.Category;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "knowledge")
public interface KnowledgeClient {
    @GetMapping("/api/v1/guides")
    GuideSuggestionPage findGuides(@RequestParam("category") Category category,
                                   @RequestParam("status") String status,
                                   @RequestParam("page") int page,
                                   @RequestParam("size") int size);
}