package com.peerprep.interview;

import com.peerprep.user.Difficulty;
import com.peerprep.user.Topic;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface QuestionRepository extends JpaRepository<Question, UUID> {

  List<Question> findByTopicOrderByDifficultyAscTitleAsc(Topic topic);

  List<Question> findByTopicAndDifficultyOrderByTitleAsc(Topic topic, Difficulty difficulty);

  List<Question> findAllByOrderByTopicAscDifficultyAscTitleAsc();

  /**
   * One question for {@code candidateId} to answer: requested difficulty first (falling back to the
   * rest of the topic if that shelf is empty), questions this user has not been asked before next,
   * then random. "Asked before" mirrors the room's role rule — round 1's candidate is user_b, round
   * 2's is user_a.
   */
  @Query(
      value =
          """
          select q.*
            from questions q
           where q.topic = :topic
             and q.id <> :excludeId
           order by (q.difficulty <> :difficulty),
                    exists (select 1
                              from sessions s
                             where (s.round1_question_id = q.id and s.user_b = :candidateId)
                                or (s.round2_question_id = q.id and s.user_a = :candidateId)),
                    random()
           limit 1
          """,
      nativeQuery = true)
  Optional<Question> pickFor(
      @Param("topic") String topic,
      @Param("difficulty") String difficulty,
      @Param("candidateId") UUID candidateId,
      @Param("excludeId") UUID excludeId);
}
