package io.github.akuthan.walletledger.adapters.web.security;

import io.github.akuthan.walletledger.application.security.Role;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.Set;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * DEV ONLY: hands out a token for any subject and roles, no questions asked. It stands in for a
 * real identity provider so the API can be tried locally.
 */
@RestController
@Profile("dev")
@RequestMapping("/dev/token")
class DevTokenController {

  private final DevTokenIssuer issuer;

  DevTokenController(DevTokenIssuer issuer) {
    this.issuer = issuer;
  }

  @PostMapping
  TokenResponse issue(@Valid @RequestBody TokenRequest request) {
    return new TokenResponse(
        issuer.issue(request.subject(), request.roles()),
        "Bearer",
        DevTokenIssuer.LIFETIME.toSeconds());
  }

  /**
   * @param subject a customer id for CUSTOMER tokens, any name for ADMIN tokens
   */
  record TokenRequest(@NotBlank String subject, @NotEmpty Set<Role> roles) {}

  record TokenResponse(String accessToken, String tokenType, long expiresIn) {}
}
