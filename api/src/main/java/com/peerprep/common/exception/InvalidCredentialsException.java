package com.peerprep.common.exception;

import org.springframework.http.HttpStatus;

public class InvalidCredentialsException extends PeerPrepException {

  public InvalidCredentialsException() {
    super(HttpStatus.UNAUTHORIZED, "Invalid email or password");
  }
}
