package com.brekquater.connect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class ServiceTokensTest {

    private final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-12-26T10:00:00Z"));
    private final RestClient.Builder tokenHttp = RestClient.builder();
    private final MockRestServiceServer issuer = MockRestServiceServer.bindTo(tokenHttp).build();
    private final RestClient.Builder apiHttp = RestClient.builder();
    private final MockRestServiceServer api = MockRestServiceServer.bindTo(apiHttp).build();

    private RestClient client() {
        ConnectProperties.Client settings = new ConnectProperties.Client(URI.create("https://id.example.test/token"),
                "orders", "secret", List.of(URI.create("https://api.example.com/v1")));
        Clock clock = new Clock() {
            @Override
            public ZoneOffset getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(java.time.ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return now.get();
            }
        };
        return apiHttp.requestInterceptor(new ServiceTokens(settings, tokenHttp.build(), clock)).build();
    }

    @Test
    void keepsATokenUntilShortlyBeforeItExpires() {
        issuer.expect(times(2), requestTo("https://id.example.test/token"))
                .andExpect(content().string("grant_type=client_credentials"))
                .andExpect(header("Authorization", "Basic b3JkZXJzOnNlY3JldA=="))
                .andRespond(withSuccess("{\"access_token\":\"t\",\"expires_in\":300}", MediaType.APPLICATION_JSON));
        api.expect(times(3), requestTo("https://api.example.com/v1/apps")).andExpect(header("Authorization", "Bearer t"))
                .andRespond(withSuccess());
        RestClient client = client();

        client.get().uri("https://api.example.com/v1/apps").retrieve().toBodilessEntity();
        now.updateAndGet(t -> t.plusSeconds(269));
        client.get().uri("https://api.example.com/v1/apps").retrieve().toBodilessEntity();
        now.updateAndGet(t -> t.plusSeconds(2));
        client.get().uri("https://api.example.com/v1/apps").retrieve().toBodilessEntity();

        issuer.verify();
        api.verify();
    }

    @Test
    void theSecretIsNotPrinted() {
        assertThat(new ConnectProperties.Client(URI.create("https://id.example.test/token"), "orders", "hush", List.of())
                .toString()).contains("orders").doesNotContain("hush");
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://api.example.com.evil.test/v1/apps", "http://api.example.com/v1/apps",
            "https://api.example.com/v10/apps", "https://api.example.com:8443/v1/apps", "https://api.example.com/v1/../admin"})
    void givesTheTokenToNoOtherAddress(String address) {
        api.expect(requestTo(address)).andExpect(headerDoesNotExist("Authorization")).andRespond(withSuccess());

        client().get().uri(URI.create(address)).retrieve().toBodilessEntity();

        api.verify();
        assertThat(ServiceTokens.under(URI.create("https://api.example.com/v1"), URI.create("https://api.example.com/v1"))).isTrue();
    }
}
