package org.abduljaleel.frontend.client;

import org.abduljaleel.frontend.dto.GuideRequest;
import org.abduljaleel.frontend.dto.TicketRequest;

import java.util.LinkedHashMap;
import java.util.Map;

public final class RequestBodies {
  private RequestBodies() { }

  public static Map<String, Object> ticket(TicketRequest form, boolean editing) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("title", form.getTitle());
    body.put("description", form.getDescription());
    body.put("category", form.getCategory());
    if (editing) body.put("version", form.getVersion());
    return body;
  }

  public static Map<String, Object> guide(GuideRequest form, boolean editing) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("title", form.getTitle());
    body.put("summary", form.getSummary());
    body.put("category", form.getCategory());
    body.put("steps", form.getSteps().stream()
        .map(step -> Map.of("title", step.getTitle(), "instructions", step.getInstructions())).toList());
    if (editing) body.put("version", form.getVersion());
    return body;
  }
}
