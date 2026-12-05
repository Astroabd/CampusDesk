package org.abduljaleel.frontend.client;

import java.util.*;
import lombok.Getter;

@Getter
public class ApiFailure extends RuntimeException {
  private final int status;
  private final Map<String, String> fieldErrors;

  public ApiFailure(int status, String message, Map<String, String> fields, Throwable cause) {
    super(message, cause);
    this.status = status;
    this.fieldErrors = fields;
  }

  public ApiFailure(int status, String message, Map<String, String> fields) {
    super(message);
    this.status = status;
    this.fieldErrors = fields;
  }
}
