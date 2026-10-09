package com.peerprep.user.dto;

import com.peerprep.user.Difficulty;
import com.peerprep.user.ProgrammingLanguage;
import com.peerprep.user.Topic;
import com.peerprep.user.UserPreferences;
import java.time.LocalTime;

public record PreferencesDto(
    Topic topic,
    Difficulty difficulty,
    ProgrammingLanguage language,
    String timezone,
    LocalTime windowStart,
    LocalTime windowEnd) {

  public static PreferencesDto from(UserPreferences preferences) {
    return new PreferencesDto(
        preferences.getTopic(),
        preferences.getDifficulty(),
        preferences.getLanguage(),
        preferences.getTimezone(),
        preferences.getWindowStart(),
        preferences.getWindowEnd());
  }
}
