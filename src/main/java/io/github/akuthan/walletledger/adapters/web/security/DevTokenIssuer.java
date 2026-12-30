package io.github.akuthan.walletledger.adapters.web.security;

import io.github.akuthan.walletledger.application.security.Role;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

/** Issues short-lived tokens for local development and tests. Only exists in the dev profile. */
public class DevTokenIssuer {

  public static final Duration LIFETIME = Duration.ofHours(1);

  private final JwtEncoder encoder;
  private final Clock clock;

  DevTokenIssuer(JwtEncoder encoder, Clock clock) {
    this.encoder = encoder;
    this.clock = clock;
  }

  public String issue(String subject, Set<Role> roles) {
    Instant now = clock.instant();
    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .issuer("wallet-ledger-dev")
            .subject(subject)
            .issuedAt(now)
            .expiresAt(now.plus(LIFETIME))
            .claim(SecurityConfig.ROLES_CLAIM, roles.stream().map(Role::name).sorted().toList())
            .build();
    JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).build();
    return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
  }
}
