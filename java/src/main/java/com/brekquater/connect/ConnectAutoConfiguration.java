package com.brekquater.connect;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationManagerResolver;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationProvider;
import org.springframework.security.oauth2.server.resource.authentication.JwtIssuerAuthenticationManagerResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.client.RestClient;

@AutoConfiguration(beforeName = {
        "org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration",
        "org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration",
        "org.springframework.boot.security.oauth2.server.resource.autoconfigure.servlet.OAuth2ResourceServerAutoConfiguration"})
@EnableConfigurationProperties(ConnectProperties.class)
class ConnectAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    AuthenticationManagerResolver<HttpServletRequest> connectIssuers(ConnectProperties properties,
            ObjectProvider<TrustedIssuer> own) {
        Map<String, AuthenticationManager> managers = new HashMap<>();
        properties.issuers().values().forEach(issuer ->
                managers.put(issuer.uri(), new JwtAuthenticationProvider(TokenRules.decoder(issuer))::authenticate));
        own.forEach(issuer -> managers.put(issuer.uri(), new JwtAuthenticationProvider(issuer.decoder())::authenticate));
        if (managers.isEmpty()) {
            throw new IllegalStateException("No issuer is trusted, so every request would be refused. "
                    + "Set brekquater.connect.issuers.<name>.uri and .audience, or declare a TrustedIssuer bean.");
        }
        return new JwtIssuerAuthenticationManagerResolver(managers::get);
    }

    @Bean
    Connect connect(AuthenticationManagerResolver<HttpServletRequest> connectIssuers) {
        return new Connect(connectIssuers);
    }

    @Bean
    @ConditionalOnMissingBean(SecurityFilterChain.class)
    SecurityFilterChain connectSecurity(HttpSecurity http, Connect connect, ConnectProperties properties) throws Exception {
        connect.secure(http);
        return http.authorizeHttpRequests(requests -> requests
                .requestMatchers(properties.publicPaths().toArray(String[]::new)).permitAll()
                .anyRequest().authenticated()).build();
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty("brekquater.connect.client.id")
    ServiceTokens serviceTokens(ConnectProperties properties) {
        SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(Duration.ofSeconds(5));
        requests.setReadTimeout(Duration.ofSeconds(30));
        return new ServiceTokens(properties.client(), RestClient.builder().requestFactory(requests).build(), Clock.systemUTC());
    }
}
