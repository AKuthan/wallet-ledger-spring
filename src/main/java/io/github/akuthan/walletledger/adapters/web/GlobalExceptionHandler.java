package io.github.akuthan.walletledger.adapters.web;

import io.github.akuthan.walletledger.application.exception.ApplicationException;
import io.github.akuthan.walletledger.domain.exception.DomainException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Maps every failure to an RFC 7807 body. The switches over the sealed exception hierarchies are
 * exhaustive: adding a new exception type without deciding its HTTP status does not compile.
 */
@RestControllerAdvice
class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  @ExceptionHandler(DomainException.class)
  ProblemDetail handleDomain(DomainException ex) {
    return switch (ex) {
      case DomainException.InvalidMoney e ->
          Problems.of(HttpStatus.BAD_REQUEST, "invalid-amount", "Invalid amount", e.getMessage());
      case DomainException.CurrencyMismatch e ->
          Problems.of(
              HttpStatus.BAD_REQUEST, "currency-mismatch", "Currency mismatch", e.getMessage());
      case DomainException.InsufficientFunds e ->
          Problems.of(
              HttpStatus.UNPROCESSABLE_ENTITY,
              "insufficient-funds",
              "Insufficient funds",
              e.getMessage());
      case DomainException.IllegalTransferState e ->
          Problems.of(
              HttpStatus.CONFLICT, "illegal-transfer-state", "Illegal state", e.getMessage());
      case DomainException.UnbalancedTransaction e -> {
        log.error("Attempt to post an unbalanced ledger transaction", e);
        yield internalError();
      }
    };
  }

  @ExceptionHandler(ApplicationException.class)
  ProblemDetail handleApplication(ApplicationException ex) {
    return switch (ex) {
      case ApplicationException.NotFound e ->
          Problems.of(HttpStatus.NOT_FOUND, "not-found", "Not found", e.getMessage());
      case ApplicationException.Forbidden e ->
          Problems.of(HttpStatus.FORBIDDEN, "forbidden", "Forbidden", e.getMessage());
      case ApplicationException.Conflict e ->
          Problems.of(HttpStatus.CONFLICT, "conflict", "Conflict", e.getMessage());
      case ApplicationException.RequestInProgress e ->
          Problems.of(
              HttpStatus.CONFLICT, "request-in-progress", "Request in progress", e.getMessage());
      case ApplicationException.IdempotencyKeyReuse e ->
          Problems.of(
              HttpStatus.UNPROCESSABLE_ENTITY,
              "idempotency-key-reuse",
              "Idempotency key reused",
              e.getMessage());
      case ApplicationException.TransferRejected e -> {
        ProblemDetail problem =
            Problems.of(
                HttpStatus.UNPROCESSABLE_ENTITY,
                "transfer-rejected",
                "Transfer rejected",
                e.getMessage());
        problem.setProperty("transferId", e.transferId());
        problem.setProperty("reason", e.reason());
        yield problem;
      }
    };
  }

  @ExceptionHandler(Cursor.InvalidCursorException.class)
  ProblemDetail handleInvalidCursor(Cursor.InvalidCursorException ex) {
    return Problems.of(HttpStatus.BAD_REQUEST, "invalid-cursor", "Invalid cursor", ex.getMessage());
  }

  @ExceptionHandler(Exception.class)
  ProblemDetail handleUnexpected(Exception ex) {
    log.error("Unhandled exception", ex);
    return internalError();
  }

  @Override
  protected ResponseEntity<Object> handleMethodArgumentNotValid(
      MethodArgumentNotValidException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    List<Map<String, String>> errors =
        ex.getBindingResult().getFieldErrors().stream()
            .map(error -> error(error.getField(), error.getDefaultMessage()))
            .toList();
    return handleExceptionInternal(ex, validationProblem(errors), headers, status, request);
  }

  /**
   * Raised instead of {@link MethodArgumentNotValidException} when the handler method also has
   * constraints on individual parameters, such as a validated request header.
   */
  @Override
  protected ResponseEntity<Object> handleHandlerMethodValidationException(
      HandlerMethodValidationException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    List<Map<String, String>> errors = new ArrayList<>();
    for (ParameterValidationResult result : ex.getParameterValidationResults()) {
      if (result instanceof ParameterErrors body) {
        body.getFieldErrors().forEach(e -> errors.add(error(e.getField(), e.getDefaultMessage())));
      } else {
        String parameter = result.getMethodParameter().getParameterName();
        result
            .getResolvableErrors()
            .forEach(e -> errors.add(error(String.valueOf(parameter), e.getDefaultMessage())));
      }
    }
    return handleExceptionInternal(ex, validationProblem(errors), headers, status, request);
  }

  private static Map<String, String> error(String field, String message) {
    return Map.of("field", field, "message", String.valueOf(message));
  }

  private static ProblemDetail validationProblem(List<Map<String, String>> errors) {
    ProblemDetail problem =
        Problems.of(
            HttpStatus.BAD_REQUEST,
            "validation-failed",
            "Validation failed",
            "The request is not valid");
    problem.setProperty("errors", errors);
    return problem;
  }

  private static ProblemDetail internalError() {
    return Problems.of(
        HttpStatus.INTERNAL_SERVER_ERROR,
        "internal-error",
        "Internal error",
        "An unexpected error occurred");
  }
}
