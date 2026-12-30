package io.github.akuthan.walletledger.adapters.web.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Dev-only replacement for an identity provider. An RSA key pair is generated in memory at startup,
 * so no key material exists in the repository or in configuration and every restart invalidates old
 * tokens. Outside the "dev" profile none of this exists and the service validates tokens against
 * the JWK set of a real issuer.
 */
@Configuration
@Profile("dev")
class DevJwtConfig {

  @Bean
  RSAKey devSigningKey() throws NoSuchAlgorithmException {
    KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
    generator.initialize(2048);
    KeyPair keyPair = generator.generateKeyPair();
    return new RSAKey.Builder((RSAPublicKey) keyPair.getPublic())
        .privateKey((RSAPrivateKey) keyPair.getPrivate())
        .keyID(UUID.randomUUID().toString())
        .build();
  }

  @Bean
  JwtDecoder jwtDecoder(RSAKey devSigningKey) throws JOSEException {
    return NimbusJwtDecoder.withPublicKey(devSigningKey.toRSAPublicKey()).build();
  }

  @Bean
  JwtEncoder jwtEncoder(RSAKey devSigningKey) {
    return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(devSigningKey)));
  }

  @Bean
  DevTokenIssuer devTokenIssuer(JwtEncoder jwtEncoder, Clock clock) {
    return new DevTokenIssuer(jwtEncoder, clock);
  }
}
