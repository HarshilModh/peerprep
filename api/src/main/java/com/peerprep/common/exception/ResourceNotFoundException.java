package com.peerprep.common.exception;

import org.springframework.http.HttpStatus;

public class ResourceNotFoundException extends PeerPrepException {

  public ResourceNotFoundException(String message) {
    super(HttpStatus.NOT_FOUND, message);
  }
}
