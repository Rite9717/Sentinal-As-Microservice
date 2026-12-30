package com.sentinal.auth.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;

@Service
@Slf4j
public class PwnedPasswordService {

    private final RestClient restClient;
    private final boolean enabled;
    private final String baseUrl;

    @Autowired
    public PwnedPasswordService(
            @Value("${sentinal.security.hibp-check-enabled:false}") boolean enabled,
            @Value("${sentinal.security.hibp-api-url:https://api.pwnedpasswords.com/range}") String baseUrl
    ) {
        this(defaultRestClient(), enabled, baseUrl);
    }

    PwnedPasswordService(RestClient restClient, boolean enabled, String baseUrl) {
        this.restClient = restClient;
        this.enabled = enabled;
        this.baseUrl = baseUrl == null ? "" : baseUrl.replaceAll("/+$", "");
    }

    public boolean isCompromised(String password) {
        if (!enabled || password == null || password.isEmpty() || baseUrl.isBlank()) {
            return false;
        }
        String sha1 = sha1HexUpper(password);
        String prefix = sha1.substring(0, 5);
        String suffix = sha1.substring(5);

        try {
            String body = restClient.get()
                    .uri(baseUrl + "/{prefix}", prefix)
                    .header("Add-Padding", "true")
                    .header("User-Agent", "Sentinal-Auth-Service")
                    .retrieve()
                    .body(String.class);
            return containsSuffix(body, suffix);
        } catch (Exception exception) {
            log.warn("HIBP password breach check skipped due to lookup error: {}", exception.getMessage());
            return false;
        }
    }

    static boolean containsSuffix(String responseBody, String targetSuffix) {
        if (responseBody == null || responseBody.isBlank()) {
            return false;
        }
        for (String line : responseBody.split("\\R")) {
            int separator = line.indexOf(':');
            if (separator <= 0) {
                continue;
            }
            String candidate = line.substring(0, separator).trim();
            if (candidate.equalsIgnoreCase(targetSuffix)) {
                String countPart = line.substring(separator + 1).trim();
                try {
                    return Long.parseLong(countPart) > 0;
                } catch (NumberFormatException ignored) {
                    return true;
                }
            }
        }
        return false;
    }

    static String sha1HexUpper(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().withUpperCase().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-1 algorithm is unavailable", exception);
        }
    }

    private static RestClient defaultRestClient() {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(2));
        return RestClient.builder()
                .requestFactory(requestFactory)
                .build();
    }
}
