package com.peerprep.common.exception;

import org.springframework.http.HttpStatus;

public class IncompleteQueueCriteriaException extends PeerPrepException {

  public IncompleteQueueCriteriaException() {
    super(
        HttpStatus.BAD_REQUEST,
        "Specify topic, difficulty, and language — or save preferences first");
  }
}
