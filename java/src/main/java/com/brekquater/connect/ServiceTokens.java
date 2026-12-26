package com.brekquater.connect;

import java.io.IOException;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.springframework.http.HttpRequest;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

/**
 * Adds this application's own token to its calls to other APIs. Give it to a client with
 * {@code RestClient.builder().requestInterceptor(serviceTokens)}. A call to an address that is not listed in
 * {@code brekquater.connect.client.calls} goes out without a token.
 */
public final class ServiceTokens implements ClientHttpRequestInterceptor {

    private static final Duration EARLY = Duration.ofSeconds(30);

    private final ConnectProperties.Client client;
    private final RestClient http;
    private final Clock clock;
    private String token;
    private Instant renewAt = Instant.MIN;

    ServiceTokens(ConnectProperties.Client client, RestClient http, Clock clock) {
        this.client = client;
        this.http = http;
        this.clock = clock;
    }

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
            throws IOException {
        if (client.calls().stream().anyMatch(base -> under(base, request.getURI()))) {
            request.getHeaders().setBearerAuth(token());
        }
        return execution.execute(request, body);
    }

    /** Compares the parts, since "https://api.example.com" is also how "https://api.example.com.evil.test" begins. */
    static boolean under(URI base, URI target) {
        String path = base.getPath().endsWith("/") ? base.getPath() : base.getPath() + "/";
        return base.getScheme().equalsIgnoreCase(target.getScheme())
                && base.getHost().equalsIgnoreCase(target.getHost())
                && base.getPort() == target.getPort()
                && (target.normalize().getPath() + "/").startsWith(path);
    }

    // ponytail: one lock, held while the token is fetched; fine until one application calls at a very high rate.
    private synchronized String token() {
        if (!clock.instant().isBefore(renewAt)) {
            LinkedMultiValueMap<String, String> form = new LinkedMultiValueMap<>(
                    Map.of("grant_type", java.util.List.of("client_credentials")));
            Answer answer = http.post().uri(client.tokenUri())
                    .headers(headers -> headers.setBasicAuth(client.id(), client.secret()))
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                    .retrieve().body(Answer.class);
            if (answer == null || answer.access_token() == null) {
                throw new IllegalStateException("The token endpoint answered without a token");
            }
            token = answer.access_token();
            renewAt = clock.instant().plusSeconds(answer.expires_in()).minus(EARLY);
        }
        return token;
    }

    record Answer(String access_token, long expires_in) {}
}
