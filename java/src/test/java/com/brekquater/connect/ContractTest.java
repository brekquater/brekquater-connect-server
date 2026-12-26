package com.brekquater.connect;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

/** Every case of the contract, sent to a running application over HTTP. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ContractTest {

    private static final Path CONTRACT = Path.of("..", "contract");
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Contract contract = read();
    private static final HttpServer keys = serveKeys();

    @LocalServerPort
    int port;

    record Contract(String issuer, String audience, List<Case> cases) {}

    record Case(String name, String token, boolean accepted, String subject, List<String> scopes) {

        @Override
        public String toString() {
            return name;
        }
    }

    record Me(String subject, List<String> scopes) {}

    @DynamicPropertySource
    static void settings(DynamicPropertyRegistry registry) {
        registry.add("brekquater.connect.issuers.people.uri", contract::issuer);
        registry.add("brekquater.connect.issuers.people.audience", contract::audience);
        registry.add("brekquater.connect.issuers.people.jwk-set-uri", () -> "http://localhost:" + keys.getAddress().getPort() + "/jwks");
        registry.add("brekquater.connect.public-paths", () -> "/status");
    }

    static Stream<Case> cases() {
        return contract.cases().stream();
    }

    @ParameterizedTest
    @MethodSource("cases")
    void followsTheContract(Case it) throws Exception {
        HttpResponse<String> response = get("/me", it.token());

        if (it.accepted()) {
            assertThat(response.statusCode()).isEqualTo(200);
            Me me = JSON.readValue(response.body(), Me.class);
            assertThat(me.subject()).isEqualTo(it.subject());
            assertThat(me.scopes()).containsExactlyInAnyOrderElementsOf(it.scopes());
        } else {
            assertThat(response.statusCode()).isEqualTo(401);
            assertThat(response.headers().firstValue("WWW-Authenticate")).hasValue("Bearer error=\"invalid_token\"");
            assertThat(response.headers().firstValue("Content-Type").orElse("")).startsWith("application/problem+json");
            assertThat(response.body()).contains("The access token is not valid.");
        }
    }

    @Test
    void needsATokenExceptOnPublicPaths() throws Exception {
        assertThat(get("/status", null).statusCode()).isEqualTo(200);
        HttpResponse<String> response = get("/me", null);
        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.headers().firstValue("WWW-Authenticate")).hasValue("Bearer");
    }

    @Test
    void refusesATokenWithoutTheScope() throws Exception {
        HttpResponse<String> response = get("/admin", contract.cases().getFirst().token());
        assertThat(response.statusCode()).isEqualTo(403);
        assertThat(response.headers().firstValue("WWW-Authenticate")).hasValue("Bearer error=\"insufficient_scope\"");
    }

    private HttpResponse<String> get(String path, String token) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return HttpClient.newHttpClient().send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    @AfterAll
    static void stop() {
        keys.stop(0);
    }

    private static Contract read() {
        return JSON.readValue(CONTRACT.resolve("cases.json").toFile(), Contract.class);
    }

    private static HttpServer serveKeys() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            byte[] body = Files.readAllBytes(CONTRACT.resolve("jwks.json"));
            server.createContext("/jwks", exchange -> {
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @EnableMethodSecurity
    @Import(Controller.class)
    static class App {}

    @RestController
    static class Controller {

        @GetMapping("/status")
        String status() {
            return "up";
        }

        @GetMapping("/me")
        Me me(JwtAuthenticationToken caller) {
            return new Me(caller.getName(), caller.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                    .filter(authority -> authority.startsWith("SCOPE_")).map(authority -> authority.substring(6)).toList());
        }

        @GetMapping("/admin")
        @PreAuthorize("hasAuthority('SCOPE_admin')")
        String admin() {
            return "admin";
        }
    }
}
