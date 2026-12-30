package com.sentinal.api_gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        http.csrf(ServerHttpSecurity.CsrfSpec::disable);

        http.authorizeExchange(exchanges -> exchanges
                .pathMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .pathMatchers("/error", "/actuator/health/**", "/actuator/info", "/actuator/prometheus").permitAll()
                .pathMatchers("/api/auth/register", "/api/auth/login", "/api/auth/test", "/api/auth/providers", "/api/auth/oauth2/exchange").permitAll()
                .pathMatchers("/oauth2/**", "/login/**").permitAll()
                .pathMatchers("/api/instances/internal/**").denyAll()
                .pathMatchers("/api/remediations/internal/**").denyAll()
                .pathMatchers("/api/incidents/internal", "/api/incidents/internal/**").denyAll()
                .anyExchange().authenticated()
        );

        http.oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()));

        return http.build();
    }
}
