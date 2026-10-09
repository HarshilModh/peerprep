package com.peerprep.session;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param roundDuration target length of each interviewer/candidate round (countdown only)
 */
@ConfigurationProperties(prefix = "peerprep.session")
public record SessionProperties(Duration roundDuration) {}
