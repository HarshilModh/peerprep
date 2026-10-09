package com.peerprep.common.exception;

import org.springframework.http.HttpStatus;

public class EmailAlreadyRegisteredException extends PeerPrepException {

  public EmailAlreadyRegisteredException() {
    super(HttpStatus.CONFLICT, "An account with this email already exists");
  }
}
