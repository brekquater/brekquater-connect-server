package com.brekquater.connect;

import java.net.URI;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param issuers whose tokens this API accepts, by any name you like
 * @param publicPaths paths that need no token, for example {@code /v1/status}
 * @param client this application's own identity, for calling other APIs
 */
@ConfigurationProperties("brekquater.connect")
public record ConnectProperties(@DefaultValue Map<String, Issuer> issuers, @DefaultValue List<String> publicPaths,
        Client client) {

    /**
     * @param uri exactly the {@code iss} of its tokens
     * @param audience this API's name in the {@code aud} of its tokens
     * @param jwkSetUri where its public keys are; found through the issuer's discovery document when left out
     */
    public record Issuer(String uri, String audience, String jwkSetUri) {

        public Issuer {
            if (uri == null || uri.isBlank()) {
                throw new IllegalArgumentException("brekquater.connect.issuers.<name>.uri is not set");
            }
            if (audience == null || audience.isBlank()) {
                throw new IllegalArgumentException("brekquater.connect.issuers.<name>.audience is not set: without it, "
                        + "a token made for any other API of the same issuer would be accepted");
            }
        }
    }

    /**
     * @param tokenUri the issuer's token endpoint
     * @param calls base addresses that get the token; no other address ever does
     */
    public record Client(URI tokenUri, String id, String secret, @DefaultValue List<URI> calls) {

        /** Without the secret, which would otherwise end up in any log that prints these settings. */
        @Override
        public String toString() {
            return "Client[tokenUri=%s, id=%s, calls=%s]".formatted(tokenUri, id, calls);
        }
    }
}
