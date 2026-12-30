package com.sentinal.auth.config;

import com.sentinal.auth.dto.Response;
import com.sentinal.auth.service.AuthService;
import com.sentinal.auth.service.OAuth2ExchangeCodeStore;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Component
public class OAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {

    private final AuthService authService;
    private final OAuth2ExchangeCodeStore exchangeCodeStore;
    private final String frontendRedirectUrl;

    public OAuth2LoginSuccessHandler(
            AuthService authService,
            OAuth2ExchangeCodeStore exchangeCodeStore,
            @Value("${sentinal.oauth2.frontend-redirect-url:http://localhost:3000}") String frontendRedirectUrl
    ) {
        this.authService = authService;
        this.exchangeCodeStore = exchangeCodeStore;
        this.frontendRedirectUrl = frontendRedirectUrl.replaceAll("/+$", "");
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) throws IOException {
        try {
            OAuth2User principal = (OAuth2User) authentication.getPrincipal();
            String sub = stringAttr(principal, "sub");
            String email = stringAttr(principal, "email");
            boolean emailVerified = booleanAttr(principal, "email_verified");
            String firstName = firstNonBlank(
                    stringAttr(principal, "given_name"),
                    firstWord(stringAttr(principal, "name"))
            );
            String lastName = stringAttr(principal, "family_name");

            Response authResponse = authService.authenticateGoogleUser(
                    sub,
                    email,
                    emailVerified,
                    firstName,
                    lastName
            );
            String code = exchangeCodeStore.issueCode(authResponse);
            response.sendRedirect(
                    frontendRedirectUrl + "/#oauth_code=" + URLEncoder.encode(code, StandardCharsets.UTF_8)
            );
        } catch (Exception exception) {
            String message = exception.getMessage() == null ? "Google authentication failed" : exception.getMessage();
            response.sendRedirect(
                    frontendRedirectUrl + "/#oauth_error=" + URLEncoder.encode(message, StandardCharsets.UTF_8)
            );
        }
    }

    private static String stringAttr(OAuth2User user, String key) {
        Object value = user.getAttributes().get(key);
        return value == null ? null : String.valueOf(value);
    }

    private static boolean booleanAttr(OAuth2User user, String key) {
        Object value = user.getAttributes().get(key);
        if (value instanceof Boolean bool) {
            return bool;
        }
        return value != null && Boolean.parseBoolean(String.valueOf(value));
    }

    private static String firstNonBlank(String primary, String fallback) {
        return primary != null && !primary.isBlank() ? primary : fallback;
    }

    private static String firstWord(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim().split("\\s+")[0];
    }
}
