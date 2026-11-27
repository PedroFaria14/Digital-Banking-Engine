package com.finora.banking.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import com.finora.banking.adapter.out.security.BCryptPasswordHasher;

class JwtConfigurationTest {

    private static final Instant NOW = Instant.parse("2026-11-27T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private final JwtConfiguration configuration = new JwtConfiguration();
    private SecretKey key;
    private JwtDecoder decoder;

    @BeforeEach
    void configure() {
        byte[] bytes = new byte[64];
        new SecureRandom().nextBytes(bytes);
        key = configuration.jwtSigningKey(Base64.getEncoder().encodeToString(bytes));
        decoder = configuration.jwtDecoder(key, CLOCK, "finora", "finora-web");
    }

    @Test
    void issuesAMinimalShortLivedTokenWithTheExpectedAlgorithm() {
        var issuer = configuration.tokenIssuer(configuration.jwtEncoder(key), CLOCK, "finora", "finora-web");
        var token = issuer.issue(128L);
        var jwt = decoder.decode(token.value());
        assertThat(jwt.getSubject()).isEqualTo("128");
        assertThat(jwt.getHeaders().get("alg")).isEqualTo("HS256");
        assertThat(jwt.getAudience()).containsExactly("finora-web");
        assertThat(jwt.getIssuedAt()).isEqualTo(NOW);
        assertThat(jwt.getExpiresAt()).isEqualTo(NOW.plusSeconds(900));
        assertThat(jwt.getClaims()).doesNotContainKeys("email", "name", "password", "passwordHash");
        assertThat(token.expiresIn()).isEqualTo(900);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "not-an-id", "9223372036854775808", "01"})
    void rejectsInvalidSubjectsEvenWithAValidSignature(String subject) {
        assertThatThrownBy(() -> decoder.decode(sign(builder -> builder.subject(subject))))
                .isInstanceOf(JwtException.class);
    }

    @ParameterizedTest
    @MethodSource("invalidClaims")
    void rejectsExpiredMissingOrMismatchedClaims(Consumer<JwtClaimsSet.Builder> change) {
        assertThatThrownBy(() -> decoder.decode(sign(change))).isInstanceOf(JwtException.class);
    }

    static Stream<Consumer<JwtClaimsSet.Builder>> invalidClaims() {
        return Stream.of(
                builder -> builder.issuer("other-issuer"),
                builder -> builder.audience(List.of("other-client")),
                builder -> builder.claims(claims -> claims.remove("exp")),
                builder -> builder.claims(claims -> claims.remove("iat")),
                builder -> builder.claims(claims -> claims.remove("aud")),
                builder -> builder.issuedAt(NOW.minusSeconds(1800)).expiresAt(NOW.minusSeconds(900)),
                builder -> builder.expiresAt(NOW.plusSeconds(901)),
                builder -> builder.issuedAt(NOW.plusSeconds(1)),
                builder -> builder.notBefore(NOW.plusSeconds(1)));
    }

    @Test
    void rejectsADifferentSigningKeyAndAlgorithm() {
        byte[] differentBytes = new byte[64];
        new SecureRandom().nextBytes(differentBytes);
        var otherKey = configuration.jwtSigningKey(Base64.getEncoder().encodeToString(differentBytes));
        String wrongSignature = configuration.jwtEncoder(otherKey).encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), validClaims().build())).getTokenValue();
        assertThatThrownBy(() -> decoder.decode(wrongSignature)).isInstanceOf(JwtException.class);
        String wrongAlgorithm = configuration.jwtEncoder(key).encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS384).build(), validClaims().build())).getTokenValue();
        assertThatThrownBy(() -> decoder.decode(wrongAlgorithm)).isInstanceOf(JwtException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "c2hvcnQ=", "not-a-base64-key"})
    void rejectsMissingWeakOrMalformedConfiguration(String secret) {
        assertThatThrownBy(() -> configuration.jwtSigningKey(secret)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void hashesPasswordsWithRandomSaltAndCostTwelve() {
        var hasher = new BCryptPasswordHasher(new BCryptPasswordEncoder(12));
        String first = hasher.hash("correct horse battery!");
        String second = hasher.hash("correct horse battery!");
        assertThat(first).startsWith("$2a$12$").isNotEqualTo(second).doesNotContain("correct horse");
        assertThat(hasher.matches("correct horse battery!", first)).isTrue();
        assertThat(hasher.matches("incorrect password!", first)).isFalse();
        assertThatThrownBy(() -> hasher.hash("á".repeat(37))).isInstanceOf(IllegalArgumentException.class);
    }

    private String sign(Consumer<JwtClaimsSet.Builder> change) {
        var builder = validClaims();
        change.accept(builder);
        return configuration.jwtEncoder(key).encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), builder.build())).getTokenValue();
    }

    private JwtClaimsSet.Builder validClaims() {
        return JwtClaimsSet.builder().issuer("finora").audience(List.of("finora-web"))
                .subject("1").issuedAt(NOW).expiresAt(NOW.plusSeconds(900));
    }
}
