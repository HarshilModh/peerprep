package com.peerprep.interview;

import com.peerprep.interview.dto.QuestionDto;
import com.peerprep.user.Difficulty;
import com.peerprep.user.Topic;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class QuestionService {

  /** Sentinel for "exclude nothing": keeps the native query free of nullable-parameter tricks. */
  private static final UUID NONE = new UUID(0L, 0L);

  private final QuestionRepository questions;

  /** Joins the caller's transaction (session activation). Empty only if the topic has no bank. */
  @Transactional
  public Optional<UUID> pickFor(
      Topic topic, Difficulty difficulty, UUID candidateId, UUID excludeId) {
    return questions
        .pickFor(topic.name(), difficulty.name(), candidateId, excludeId == null ? NONE : excludeId)
        .map(Question::getId);
  }

  @Transactional(readOnly = true)
  public Map<UUID, Question> findAllById(Collection<UUID> ids) {
    return questions.findAllById(ids).stream()
        .collect(Collectors.toMap(Question::getId, Function.identity()));
  }

  /** Practice library: everything is visible — there is no partner to spoil it for. */
  @Transactional(readOnly = true)
  public List<QuestionDto> library(Topic topic, Difficulty difficulty) {
    List<Question> found;
    if (topic != null && difficulty != null) {
      found = questions.findByTopicAndDifficultyOrderByTitleAsc(topic, difficulty);
    } else if (topic != null) {
      found = questions.findByTopicOrderByDifficultyAscTitleAsc(topic);
    } else {
      found = questions.findAllByOrderByTopicAscDifficultyAscTitleAsc();
    }
    return found.stream()
        .filter(q -> difficulty == null || q.getDifficulty() == difficulty)
        .map(QuestionDto::full)
        .toList();
  }
}
