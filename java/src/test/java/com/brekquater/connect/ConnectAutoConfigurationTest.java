package com.brekquater.connect;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jwt.JwtDecoder;

class ConnectAutoConfigurationTest {

    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ConnectAutoConfiguration.class))
            .withUserConfiguration(Web.class);

    @Test
    void refusesToStartWithoutAnIssuer() {
        runner.run(context -> assertThat(context).getFailure().rootCause().hasMessageContaining("No issuer is trusted"));
    }

    @Test
    void refusesToStartWithoutAnAudience() {
        runner.withPropertyValues("brekquater.connect.issuers.people.uri=https://id.example.test")
                .run(context -> assertThat(context).getFailure().rootCause().hasMessageContaining("audience is not set"));
    }

    @Test
    void takesAnApplicationsOwnIssuerAndStartsWhileARemoteOneIsAsleep() {
        runner.withBean(TrustedIssuer.class, () -> new TrustedIssuer("own", (JwtDecoder) token -> null))
                .withPropertyValues("brekquater.connect.issuers.people.uri=https://asleep.example.test",
                        "brekquater.connect.issuers.people.audience=orders-api")
                .run(context -> assertThat(context).hasNotFailed().hasSingleBean(Connect.class).doesNotHaveBean(ServiceTokens.class));
    }

    @EnableWebSecurity
    static class Web {}
}
