package com.peerprep.common.exception;

import org.springframework.http.HttpStatus;

public class InvalidSessionTransitionException extends PeerPrepException {

  public InvalidSessionTransitionException(String message) {
    super(HttpStatus.CONFLICT, message);
  }
}
