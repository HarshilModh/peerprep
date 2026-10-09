package com.peerprep.session.dto;

import com.peerprep.interview.dto.QuestionDto;

/**
 * One interviewer/candidate round, from the viewer's point of view.
 *
 * @param question null while locked: the viewer is this round's candidate and it hasn't started yet
 *     (no peeking at your own upcoming question), or no question could be assigned
 */
public record RoundDto(int number, boolean youAreCandidate, QuestionDto question) {}
