package com.brekquater.connect;

import java.util.Objects;
import org.springframework.security.oauth2.jwt.JwtDecoder;

/**
 * An issuer whose tokens this API accepts. Most come from {@link ConnectProperties}. An application that signs its own
 * tokens declares a bean of this type with the decoder that knows its key; the decoder has to check everything.
 */
public record TrustedIssuer(String uri, JwtDecoder decoder) {

    public TrustedIssuer {
        Objects.requireNonNull(uri);
        Objects.requireNonNull(decoder);
    }
}
