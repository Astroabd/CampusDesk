package org.abduljaleel.frontend.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum Category {
  NETWORK("Network"),
  ACCOUNT_ACCESS("Account access"),
  HARDWARE("Hardware"),
  DEVELOPMENT_TOOLS("Development tools"),
  OTHER("Other");
  private final String label;
}
