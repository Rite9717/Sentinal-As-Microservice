package com.sentinal.auth.service;

import com.sentinal.auth.dto.Response;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class OAuth2ExchangeCodeStore {

    private static final long TTL_SECONDS = 60;
    private final SecureRandom secureRandom = new SecureRandom();
    private final Map<String, Entry> entries = new ConcurrentHashMap<>();

    public String issueCode(Response response) {
        purgeExpired();
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        String code = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        entries.put(code, new Entry(response, Instant.now().plusSeconds(TTL_SECONDS)));
        return code;
    }

    public Optional<Response> consumeCode(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        Entry entry = entries.remove(code.trim());
        if (entry == null || Instant.now().isAfter(entry.expiresAt())) {
            return Optional.empty();
        }
        return Optional.of(entry.response());
    }

    private void purgeExpired() {
        Instant now = Instant.now();
        entries.entrySet().removeIf(item -> now.isAfter(item.getValue().expiresAt()));
    }

    private record Entry(Response response, Instant expiresAt) {
    }
}
