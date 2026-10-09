package com.peerprep.ai;

import com.peerprep.feedback.SessionFeedback;

/** Seam between job orchestration and the LLM call, so the job is unit-testable with a mock. */
public interface FeedbackSynthesizer {

  SynthesizedFeedback synthesize(SessionFeedback first, SessionFeedback second);
}
