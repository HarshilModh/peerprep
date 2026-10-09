package com.peerprep.common.exception;

import org.springframework.http.HttpStatus;

public class AlreadyInSessionException extends PeerPrepException {

  public AlreadyInSessionException() {
    super(HttpStatus.CONFLICT, "You already have a live session — finish or leave it first");
  }
}
