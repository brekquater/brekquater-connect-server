package com.brekquater.connect;

import static org.assertj.core.api.Assertions.assertThat;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.Date;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** The shortest configuration of the README: an issuer's address and an audience, and nothing else. */
@SpringBootTest(classes = ContractTest.App.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DefaultsTest {

    private static final RSAKey KEY = key();
    private static final HttpServer issuer = issuer();

    @LocalServerPort
    int port;

    @DynamicPropertySource
    static void settings(DynamicPropertyRegistry registry) {
        registry.add("brekquater.connect.issuers.people.uri", DefaultsTest::address);
        registry.add("brekquater.connect.issuers.people.audience", () -> "orders-api");
    }

    @Test
    void everyPathNeedsAToken() throws Exception {
        assertThat(status("/status", null)).isEqualTo(401);
        assertThat(status("/me", null)).isEqualTo(401);
    }

    @Test
    void takesOnlyTheAlgorithmsOfTheContract() throws Exception {
        assertThat(status("/me", token(JWSAlgorithm.RS256))).isEqualTo(200);
        assertThat(status("/me", token(JWSAlgorithm.RS512))).isEqualTo(401);
    }

    private int status(String path, String token) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return HttpClient.newHttpClient().send(request.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private static String token(JWSAlgorithm algorithm) throws Exception {
        SignedJWT token = new SignedJWT(new JWSHeader.Builder(algorithm).keyID("k").build(), new JWTClaimsSet.Builder()
                .issuer(address()).audience("orders-api").subject("user-1")
                .expirationTime(Date.from(Instant.now().plusSeconds(300))).build());
        token.sign(new RSASSASigner(KEY));
        return token.serialize();
    }

    @AfterAll
    static void stop() {
        issuer.stop(0);
    }

    private static String address() {
        return "http://localhost:" + issuer.getAddress().getPort();
    }

    private static RSAKey key() {
        try {
            return new RSAKeyGenerator(2048).keyID("k").generate();
        } catch (com.nimbusds.jose.JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    private static HttpServer issuer() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            String self = "http://localhost:" + server.getAddress().getPort();
            answer(server, "/.well-known/openid-configuration", "{\"issuer\":\"%s\",\"jwks_uri\":\"%s/jwks\"}".formatted(self, self));
            answer(server, "/jwks", new JWKSet(KEY).toString());
            server.start();
            return server;
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static void answer(HttpServer server, String path, String json) {
        server.createContext(path, exchange -> {
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, json.length());
            exchange.getResponseBody().write(json.getBytes());
            exchange.close();
        });
    }
}
