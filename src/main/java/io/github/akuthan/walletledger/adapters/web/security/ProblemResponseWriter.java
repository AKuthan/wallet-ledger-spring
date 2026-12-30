package io.github.akuthan.walletledger.adapters.web.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.akuthan.walletledger.adapters.web.Problems;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

/** Writes problem details from servlet filters, where the MVC exception handling does not apply. */
@Component
class ProblemResponseWriter {

  private final ObjectMapper objectMapper;

  ProblemResponseWriter(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  void write(HttpServletResponse response, HttpStatus status, String code, String detail)
      throws IOException {
    response.setStatus(status.value());
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    objectMapper.writeValue(
        response.getOutputStream(), Problems.of(status, code, status.getReasonPhrase(), detail));
  }
}
