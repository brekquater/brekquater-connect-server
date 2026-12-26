package com.brekquater.connect;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.authentication.AuthenticationManagerResolver;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;

/**
 * Applies token checking to an application's own {@code SecurityFilterChain}. An application without one gets a chain
 * that lets only {@code public-paths} through without a token.
 *
 * <pre>
 * SecurityFilterChain api(HttpSecurity http, Connect connect) throws Exception {
 *     connect.secure(http);
 *     return http.authorizeHttpRequests(r -&gt; r
 *             .requestMatchers("/v1/admin/**").hasAuthority("SCOPE_admin")
 *             .anyRequest().authenticated()).build();
 * }
 * </pre>
 */
public final class Connect {

    private final AuthenticationManagerResolver<HttpServletRequest> issuers;

    Connect(AuthenticationManagerResolver<HttpServletRequest> issuers) {
        this.issuers = issuers;
    }

    public void secure(HttpSecurity http) throws Exception {
        ProblemResponses problems = new ProblemResponses();
        // Tokens in a header and no cookies, so there is nothing for a cross-site request to ride on.
        http.csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .oauth2ResourceServer(server -> server
                        .authenticationManagerResolver(issuers)
                        .authenticationEntryPoint(problems)
                        .accessDeniedHandler(problems))
                .exceptionHandling(errors -> errors.authenticationEntryPoint(problems).accessDeniedHandler(problems));
    }
}
