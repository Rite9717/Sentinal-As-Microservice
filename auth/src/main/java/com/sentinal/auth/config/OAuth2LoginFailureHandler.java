package com.sentinal.auth.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Component
public class OAuth2LoginFailureHandler implements AuthenticationFailureHandler {

    private final String frontendRedirectUrl;

    public OAuth2LoginFailureHandler(
            @Value("${sentinal.oauth2.frontend-redirect-url:http://localhost:3000}") String frontendRedirectUrl
    ) {
        this.frontendRedirectUrl = frontendRedirectUrl.replaceAll("/+$", "");
    }

    @Override
    public void onAuthenticationFailure(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception
    ) throws IOException {
        String message = exception.getMessage() == null || exception.getMessage().isBlank()
                ? "Google sign-in failed"
                : exception.getMessage();
        response.sendRedirect(
                frontendRedirectUrl + "/#oauth_error=" + URLEncoder.encode(message, StandardCharsets.UTF_8)
        );
    }
}
