package com.finora.banking.infrastructure.security;

import com.finora.banking.adapter.out.security.JwtTokenIssuer;
import com.finora.banking.application.port.out.TokenIssuer;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

@Configuration(proxyBeanMethods = false)
public class JwtConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    SecretKey jwtSigningKey(@Value("${finora.security.jwt.secret}") String encodedSecret) {
        byte[] key;
        try {
            key = Base64.getDecoder().decode(encodedSecret);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("JWT_SECRET must be valid Base64");
        }
        if (key.length < 32) {
            throw new IllegalArgumentException("JWT_SECRET must contain at least 32 random bytes");
        }
        return new SecretKeySpec(key, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey jwtSigningKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSigningKey));
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey jwtSigningKey, Clock clock,
                          @Value("${finora.security.jwt.issuer}") String issuer,
                          @Value("${finora.security.jwt.audience}") String audience) {
        var decoder = NimbusJwtDecoder.withSecretKey(jwtSigningKey).macAlgorithm(MacAlgorithm.HS256).build();
        var timestamps = new JwtTimestampValidator(Duration.ZERO);
        timestamps.setClock(clock);
        OAuth2TokenValidator<Jwt> claims = jwt -> validateRequiredClaims(jwt, clock, audience);
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(timestamps, new JwtIssuerValidator(issuer), claims));
        return decoder;
    }

    @Bean
    TokenIssuer tokenIssuer(JwtEncoder encoder, Clock clock,
                            @Value("${finora.security.jwt.issuer}") String issuer,
                            @Value("${finora.security.jwt.audience}") String audience) {
        return new JwtTokenIssuer(encoder, clock, issuer, audience);
    }

    private OAuth2TokenValidatorResult validateRequiredClaims(Jwt jwt, Clock clock, String audience) {
        boolean validSubject;
        try {
            validSubject = jwt.getSubject() != null && jwt.getSubject().matches("[1-9][0-9]*")
                    && Long.parseLong(jwt.getSubject()) > 0;
        } catch (NumberFormatException exception) {
            validSubject = false;
        }
        boolean validTimes = jwt.getIssuedAt() != null && jwt.getExpiresAt() != null
                && !jwt.getIssuedAt().isAfter(clock.instant())
                && jwt.getExpiresAt().isAfter(jwt.getIssuedAt())
                && Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt()).compareTo(Duration.ofMinutes(15)) <= 0;
        if (validSubject && validTimes && jwt.getAudience() != null && jwt.getAudience().contains(audience)) {
            return OAuth2TokenValidatorResult.success();
        }
        return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Required token claims are invalid", null));
    }
}
