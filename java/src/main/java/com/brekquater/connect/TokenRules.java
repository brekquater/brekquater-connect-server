package com.brekquater.connect;

import java.util.List;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.SupplierJwtDecoder;

/** What makes a token acceptable. The same rules, in words and as cases, are in this repository's contract folder. */
final class TokenRules {

    private TokenRules() {}

    /** Reads the issuer's keys on the first request, so an API starts while its issuer is asleep. */
    static JwtDecoder decoder(ConnectProperties.Issuer issuer) {
        return new SupplierJwtDecoder(() -> {
            NimbusJwtDecoder decoder = (issuer.jwkSetUri() == null
                    ? NimbusJwtDecoder.withIssuerLocation(issuer.uri())
                    : NimbusJwtDecoder.withJwkSetUri(issuer.jwkSetUri()))
                    .jwsAlgorithms(allowed -> allowed.addAll(List.of(SignatureAlgorithm.RS256, SignatureAlgorithm.ES256)))
                    .build();
            decoder.setJwtValidator(rules(issuer));
            return decoder;
        });
    }

    private static OAuth2TokenValidator<Jwt> rules(ConnectProperties.Issuer issuer) {
        return new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(issuer.uri()),
                new JwtClaimValidator<>("exp", expiry -> expiry != null),
                new JwtClaimValidator<List<String>>("aud", audience -> audience != null && audience.contains(issuer.audience())));
    }
}
