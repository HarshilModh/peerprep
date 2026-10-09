package com.peerprep.common.exception;

import org.springframework.http.HttpStatus;

/** Base class for all domain errors; GlobalExceptionHandler maps these to RFC 7807 responses. */
public abstract class PeerPrepException extends RuntimeException {

  private final HttpStatus status;

  protected PeerPrepException(HttpStatus status, String message) {
    super(message);
    this.status = status;
  }

  public HttpStatus getStatus() {
    return status;
  }
}
