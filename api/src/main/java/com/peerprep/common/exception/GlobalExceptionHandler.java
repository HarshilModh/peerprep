package com.peerprep.common.exception;

import java.util.Map;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

// [Spring] @RestControllerAdvice registers this bean as a global interceptor for exceptions
// thrown by any controller: Spring catches the exception after it escapes the handler method
// and routes it to the matching @ExceptionHandler below instead of returning a raw 500 page.
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

  @ExceptionHandler(PeerPrepException.class)
  public ProblemDetail handleDomainError(PeerPrepException ex) {
    return ProblemDetail.forStatusAndDetail(ex.getStatus(), ex.getMessage());
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ProblemDetail handleValidationError(MethodArgumentNotValidException ex) {
    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Request validation failed");
    Map<String, String> errors =
        ex.getBindingResult().getFieldErrors().stream()
            .collect(
                Collectors.toMap(
                    fieldError -> fieldError.getField(),
                    fieldError -> String.valueOf(fieldError.getDefaultMessage()),
                    (first, second) -> first));
    problem.setProperty("errors", errors);
    return problem;
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ProblemDetail handleUnreadableBody(HttpMessageNotReadableException ex) {
    // Covers malformed JSON and invalid enum values — client error, not a 500.
    return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Malformed request body");
  }

  @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
  public ProblemDetail handleConcurrentUpdate(ObjectOptimisticLockingFailureException ex) {
    // @Version lost a race (e.g. both partners swapped rounds at the same instant). The other
    // write won; the client just refetches.
    return ProblemDetail.forStatusAndDetail(
        HttpStatus.CONFLICT, "This was changed by someone else just now — refresh and retry");
  }

  @ExceptionHandler(Exception.class)
  public ProblemDetail handleUnexpectedError(Exception ex) {
    log.error("Unhandled exception", ex);
    return ProblemDetail.forStatusAndDetail(
        HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred");
  }
}
