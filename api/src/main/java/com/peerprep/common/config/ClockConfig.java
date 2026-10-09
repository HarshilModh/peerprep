package com.peerprep.common.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Single source of "now" for the whole app. Services inject {@link Clock} instead of calling
 * Instant.now() so tests can substitute a fixed Clock and control time (timeouts, expiry).
 */
@Configuration
public class ClockConfig {

  @Bean
  public Clock clock() {
    return Clock.systemUTC();
  }
}
