package com.peerprep.matching.dto;

import com.peerprep.user.Difficulty;
import com.peerprep.user.ProgrammingLanguage;
import com.peerprep.user.Topic;

/** All fields optional: anything missing falls back to the user's saved preferences. */
public record JoinQueueRequest(Topic topic, Difficulty difficulty, ProgrammingLanguage language) {

  public static JoinQueueRequest empty() {
    return new JoinQueueRequest(null, null, null);
  }
}
