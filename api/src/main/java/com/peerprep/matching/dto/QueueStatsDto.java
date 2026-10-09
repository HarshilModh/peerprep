package com.peerprep.matching.dto;

import com.peerprep.user.Topic;
import java.util.List;

public record QueueStatsDto(List<TopicStats> topics) {

  /**
   * @param waiting entries currently WAITING in this topic
   * @param typicalWaitSeconds average join-to-match time over the last 24h; null if no matches
   */
  public record TopicStats(Topic topic, long waiting, Long typicalWaitSeconds) {}
}
