package io.github.akuthan.walletledger.adapters.web.security;

import io.github.akuthan.walletledger.application.security.Actor;
import io.github.akuthan.walletledger.application.security.Role;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** Translates the authenticated JWT into the application's {@link Actor}. */
public final class Actors {

  static final String ROLE_PREFIX = "ROLE_";

  private Actors() {}

  public static Actor from(JwtAuthenticationToken authentication) {
    Set<String> known = Arrays.stream(Role.values()).map(Role::name).collect(Collectors.toSet());
    Set<Role> roles =
        authentication.getAuthorities().stream()
            .map(GrantedAuthority::getAuthority)
            .filter(authority -> authority.startsWith(ROLE_PREFIX))
            .map(authority -> authority.substring(ROLE_PREFIX.length()))
            .filter(known::contains)
            .map(Role::valueOf)
            .collect(Collectors.toUnmodifiableSet());
    return new Actor(authentication.getName(), roles);
  }
}
