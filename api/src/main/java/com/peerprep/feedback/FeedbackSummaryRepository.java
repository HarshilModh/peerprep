package com.peerprep.feedback;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FeedbackSummaryRepository extends JpaRepository<FeedbackSummary, UUID> {

  List<FeedbackSummary> findTop10ByStatusOrderByUpdatedAtAsc(SynthesisStatus status);
}
