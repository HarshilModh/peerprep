package com.peerprep.matching;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param acceptWindow how long both users have to accept a match
 * @param adjacentSearchAfter wait time after which adjacent difficulties become acceptable
 * @param broadSearchAfter wait time after which any difficulty (and language) is acceptable
 * @param staleAfter grace period before a WAITING entry whose owner stopped heartbeating expires
 * @param maxWait hard cap on time in queue, online or not
 */
@ConfigurationProperties(prefix = "peerprep.matching")
public record MatchingProperties(
    Duration acceptWindow,
    Duration adjacentSearchAfter,
    Duration broadSearchAfter,
    Duration staleAfter,
    Duration maxWait) {}
