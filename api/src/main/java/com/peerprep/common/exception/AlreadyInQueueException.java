package com.peerprep.common.exception;

import org.springframework.http.HttpStatus;

public class AlreadyInQueueException extends PeerPrepException {

  public AlreadyInQueueException() {
    super(HttpStatus.CONFLICT, "You already have an active queue entry");
  }
}
