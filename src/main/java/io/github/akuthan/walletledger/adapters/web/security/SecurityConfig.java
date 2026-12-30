package io.github.akuthan.walletledger.adapters.web.security;

import io.github.akuthan.walletledger.application.port.out.RateLimiter;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;

/**
 * Stateless JWT resource server. Coarse rules (who may call an endpoint at all) live here; the
 * fine-grained rule "a customer only touches their own wallets" is enforced in the use cases.
 */
@Configuration
@EnableWebSecurity
class SecurityConfig {

  static final String ROLES_CLAIM = "roles";

  @Bean
  SecurityFilterChain apiSecurity(
      HttpSecurity http, RateLimiter rateLimiter, ProblemResponseWriter problems) throws Exception {
    AuthenticationEntryPoint unauthorized =
        (request, response, ex) ->
            problems.write(
                response,
                HttpStatus.UNAUTHORIZED,
                "unauthorized",
                "A valid bearer token is required");
    AccessDeniedHandler forbidden =
        (request, response, ex) ->
            problems.write(
                response,
                HttpStatus.FORBIDDEN,
                "forbidden",
                "You are not allowed to perform this operation");

    http.csrf(AbstractHttpConfigurer::disable)
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(
            auth ->
                auth.requestMatchers(
                        "/actuator/health",
                        "/actuator/health/**",
                        "/actuator/info",
                        "/v3/api-docs/**",
                        "/swagger-ui/**",
                        "/swagger-ui.html",
                        "/dev/token")
                    .permitAll()
                    .requestMatchers("/actuator/**")
                    .hasRole("ADMIN")
                    .requestMatchers(HttpMethod.POST, "/api/v1/customers")
                    .hasRole("ADMIN")
                    .requestMatchers("/api/v1/admin/**")
                    .hasRole("ADMIN")
                    .requestMatchers(HttpMethod.POST, "/api/v1/transfers/*/reversal")
                    .hasRole("ADMIN")
                    .anyRequest()
                    .authenticated())
        .oauth2ResourceServer(
            oauth ->
                oauth
                    .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                    .authenticationEntryPoint(unauthorized)
                    .accessDeniedHandler(forbidden))
        .exceptionHandling(
            e -> e.authenticationEntryPoint(unauthorized).accessDeniedHandler(forbidden))
        .addFilterAfter(
            new RateLimitFilter(rateLimiter, problems), BearerTokenAuthenticationFilter.class);
    return http.build();
  }

  /** Maps the {@code roles} claim to Spring authorities (CUSTOMER -> ROLE_CUSTOMER). */
  private static JwtAuthenticationConverter jwtAuthenticationConverter() {
    JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
    converter.setJwtGrantedAuthoritiesConverter(
        jwt -> {
          List<String> roles = jwt.getClaimAsStringList(ROLES_CLAIM);
          return (roles == null ? List.<String>of() : roles)
              .stream()
                  .<GrantedAuthority>map(
                      role -> new SimpleGrantedAuthority(Actors.ROLE_PREFIX + role))
                  .toList();
        });
    return converter;
  }
}
