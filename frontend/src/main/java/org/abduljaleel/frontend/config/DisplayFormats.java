package org.abduljaleel.frontend.config;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAccessor;
import java.util.Locale;
import org.springframework.stereotype.Component;

@Component("displayFormats")
public class DisplayFormats {
  private final DateTimeFormatter formatter =
      DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.ENGLISH).withZone(ZoneOffset.UTC);

  public String date(TemporalAccessor time) {
    return time == null ? "" : formatter.format(time);
  }
}
