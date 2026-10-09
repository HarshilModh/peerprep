package com.peerprep.common.exception;

import org.springframework.http.HttpStatus;

public class InvalidRefreshTokenException extends PeerPrepException {

  public InvalidRefreshTokenException() {
    super(HttpStatus.UNAUTHORIZED, "Refresh token is invalid, expired, or revoked");
  }
}
