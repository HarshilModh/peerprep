package com.peerprep;

import static org.assertj.core.api.Assertions.assertThat;

import com.github.f4b6a3.uuid.UuidCreator;
import com.peerprep.matching.QueueEntry;
import com.peerprep.matching.QueueEntryRepository;
import com.peerprep.matching.QueueStatus;
import com.peerprep.session.Session;
import com.peerprep.session.SessionRepository;
import com.peerprep.session.SessionStatus;
import com.peerprep.user.Difficulty;
import com.peerprep.user.ProgrammingLanguage;
import com.peerprep.user.Topic;
import com.peerprep.user.dto.UserDto;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Seeds an overdue PENDING_ACCEPT session directly through the repositories (the accept window is
 * 60s — too long for a test to wait out honestly) and runs the sweep.
 */
class SessionExpiryIT extends BaseIntegrationTest {

  @Autowired private QueueEntryRepository queueEntryRepository;
  @Autowired private SessionRepository sessionRepository;
  @Autowired private TransactionTemplate transactionTemplate;

  @Test
  void expiryJob_overduePendingSession_marksNoShowAndRequeuesOnlyTheAccepter()
      throws InterruptedException {
    UUID userA = registerAndGetUserId();
    UUID userB = registerAndGetUserId();
    Instant joinedAt = Instant.now().minus(Duration.ofMinutes(5));
    UUID entryA = seedEntry(userA, joinedAt);
    UUID entryB = seedEntry(userB, joinedAt);

    UUID sessionId = UuidCreator.getTimeOrderedEpoch();
    // Seed in one committed transaction (@Modifying queries require one, and the expiry job
    // runs in its own transactions, so the data must actually be committed to be visible).
    transactionTemplate.executeWithoutResult(
        tx -> {
          Session session =
              new Session(
                  sessionId,
                  userA,
                  userB,
                  Topic.ALGORITHMS,
                  Difficulty.EASY,
                  ProgrammingLanguage.CPP,
                  Instant.now().minusSeconds(5), // deadline already passed
                  Instant.now().minusSeconds(65));
          session.recordAccept(userA, Instant.now().minusSeconds(30)); // A showed up, B didn't
          // Flush: the bulk updates below execute immediately and need the FK target row.
          sessionRepository.saveAndFlush(session);
          queueEntryRepository.markMatchedIfWaiting(entryA, sessionId);
          queueEntryRepository.markMatchedIfWaiting(entryB, sessionId);
        });

    // Don't call the job directly: the real @Scheduled sweep runs every 5s in this JVM and
    // holds the ShedLock, so a manual call may be silently skipped. Polling instead proves
    // the whole pipeline — scheduler, ShedLock, service — does the expiry on its own.
    awaitStatus(sessionId, SessionStatus.NO_SHOW, Duration.ofSeconds(20));

    // Invariant 6: A (accepted) gets a FRESH WAITING entry with the original joinedAt...
    QueueEntry requeued =
        queueEntryRepository.findByUserIdAndStatus(userA, QueueStatus.WAITING).orElseThrow();
    assertThat(requeued.getId()).isNotEqualTo(entryA);
    assertThat(requeued.getJoinedAt()).isEqualTo(joinedAt);
    // ...while B (no-show) is not requeued.
    assertThat(queueEntryRepository.findByUserIdAndStatus(userB, QueueStatus.WAITING)).isEmpty();
  }

  private void awaitStatus(UUID sessionId, SessionStatus expected, Duration timeout)
      throws InterruptedException {
    Instant deadline = Instant.now().plus(timeout);
    while (Instant.now().isBefore(deadline)) {
      if (sessionRepository.findById(sessionId).orElseThrow().getStatus() == expected) {
        return;
      }
      Thread.sleep(500);
    }
    assertThat(sessionRepository.findById(sessionId).orElseThrow().getStatus()).isEqualTo(expected);
  }

  private UUID registerAndGetUserId() {
    String token =
        registerUser("expiry-" + UUID.randomUUID() + "@test.dev").getBody().accessToken();
    UserDto me =
        rest.exchange(
                "/api/v1/users/me", HttpMethod.GET, new HttpEntity<>(bearer(token)), UserDto.class)
            .getBody();
    return UUID.fromString(me.id());
  }

  private UUID seedEntry(UUID userId, Instant joinedAt) {
    QueueEntry entry =
        new QueueEntry(
            UuidCreator.getTimeOrderedEpoch(),
            userId,
            Topic.ALGORITHMS,
            Difficulty.EASY,
            ProgrammingLanguage.CPP,
            joinedAt,
            joinedAt);
    return queueEntryRepository.save(entry).getId();
  }
}
