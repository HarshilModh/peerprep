package com.peerprep.interview.dto;

import com.peerprep.interview.Question;
import com.peerprep.user.Difficulty;
import com.peerprep.user.Topic;
import java.util.List;

/**
 * @param detailsVisible false = candidate's view mid-round: hints, rubric and follow-ups are the
 *     interviewer's script and are withheld (sent as empty lists)
 */
public record QuestionDto(
    String id,
    Topic topic,
    Difficulty difficulty,
    String title,
    String prompt,
    boolean detailsVisible,
    List<String> hints,
    List<String> rubric,
    List<String> followUps) {

  public static QuestionDto full(Question q) {
    return new QuestionDto(
        q.getId().toString(),
        q.getTopic(),
        q.getDifficulty(),
        q.getTitle(),
        q.getPrompt(),
        true,
        q.hintList(),
        q.rubricList(),
        q.followUpList());
  }

  public static QuestionDto promptOnly(Question q) {
    return new QuestionDto(
        q.getId().toString(),
        q.getTopic(),
        q.getDifficulty(),
        q.getTitle(),
        q.getPrompt(),
        false,
        List.of(),
        List.of(),
        List.of());
  }
}
