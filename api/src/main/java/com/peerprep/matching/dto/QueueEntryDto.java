package com.peerprep.matching.dto;

import com.peerprep.matching.QueueEntry;
import com.peerprep.matching.QueueStatus;
import com.peerprep.user.Difficulty;
import com.peerprep.user.ProgrammingLanguage;
import com.peerprep.user.Topic;
import java.time.Instant;

public record QueueEntryDto(
    String id,
    Topic topic,
    Difficulty difficulty,
    ProgrammingLanguage language,
    QueueStatus status,
    Instant joinedAt) {

  public static QueueEntryDto from(QueueEntry entry) {
    return new QueueEntryDto(
        entry.getId().toString(),
        entry.getTopic(),
        entry.getDifficulty(),
        entry.getLanguage(),
        entry.getStatus(),
        entry.getJoinedAt());
  }
}
