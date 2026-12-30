package io.github.akuthan.walletledger.adapters.web.security;

import io.github.akuthan.walletledger.application.port.out.RateLimiter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Limits API calls per caller. Runs after authentication, so authenticated callers are limited by
 * subject and anonymous ones by remote address.
 */
class RateLimitFilter extends OncePerRequestFilter {

  private final RateLimiter rateLimiter;
  private final ProblemResponseWriter problems;

  RateLimitFilter(RateLimiter rateLimiter, ProblemResponseWriter problems) {
    this.rateLimiter = rateLimiter;
    this.problems = problems;
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    return !request.getRequestURI().startsWith("/api/");
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    if (rateLimiter.tryAcquire(callerKey(request))) {
      chain.doFilter(request, response);
      return;
    }
    response.setHeader("Retry-After", "60");
    problems.write(
        response,
        HttpStatus.TOO_MANY_REQUESTS,
        "rate-limit-exceeded",
        "Too many requests; retry later");
  }

  private static String callerKey(HttpServletRequest request) {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    boolean authenticated =
        authentication != null
            && authentication.isAuthenticated()
            && !(authentication instanceof AnonymousAuthenticationToken);
    return authenticated ? "sub:" + authentication.getName() : "ip:" + request.getRemoteAddr();
  }
}
