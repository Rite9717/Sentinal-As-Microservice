package com.sentinal.auth.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;

@Configuration
public class GoogleOAuth2Config {

    @Bean
    @ConditionalOnExpression(
            "!'${sentinal.oauth2.google.client-id:}'.trim().isEmpty() "
                    + "and !'${sentinal.oauth2.google.client-secret:}'.trim().isEmpty()"
    )
    public ClientRegistrationRepository clientRegistrationRepository(
            @Value("${sentinal.oauth2.google.client-id}") String clientId,
            @Value("${sentinal.oauth2.google.client-secret}") String clientSecret,
            @Value("${sentinal.oauth2.google.redirect-uri:{baseUrl}/login/oauth2/code/{registrationId}}") String redirectUri
    ) {
        ClientRegistration google = CommonOAuth2Provider.GOOGLE.getBuilder("google")
                .clientId(clientId.trim())
                .clientSecret(clientSecret.trim())
                .scope("openid", "profile", "email")
                .redirectUri(redirectUri)
                .build();
        return new InMemoryClientRegistrationRepository(google);
    }
}
