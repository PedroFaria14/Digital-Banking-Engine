package com.finora.banking.adapter.out.security;

import com.finora.banking.application.model.AccessToken;
import com.finora.banking.application.port.out.TokenIssuer;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

public final class JwtTokenIssuer implements TokenIssuer {

    private final JwtEncoder encoder;
    private final Clock clock;
    private final String issuer;
    private final String audience;

    public JwtTokenIssuer(JwtEncoder encoder, Clock clock, String issuer, String audience) {
        this.encoder = encoder;
        this.clock = clock;
        this.issuer = issuer;
        this.audience = audience;
    }

    @Override
    public AccessToken issue(long userId) {
        if (userId <= 0) {
            throw new IllegalArgumentException("Subject must be a positive user ID");
        }
        var now = clock.instant();
        var claims = JwtClaimsSet.builder().issuer(issuer).audience(List.of(audience))
                .subject(Long.toString(userId)).issuedAt(now).expiresAt(now.plusSeconds(900))
                .claim("jti", UUID.randomUUID().toString()).build();
        var header = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AccessToken(token, 900);
    }
}
