package com.sentinal.api_gateway.observability;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CorrelationIdFilterTest {

    @Test
    void preservesSafeIncomingCorrelationId() {
        assertThat(CorrelationIdFilter.resolve("request-123:api"))
                .isEqualTo("request-123:api");
    }

    @Test
    void replacesMalformedCorrelationId() {
        String resolved = CorrelationIdFilter.resolve("unsafe header value");

        assertThat(resolved).isNotEqualTo("unsafe header value");
        assertThat(resolved).matches("[0-9a-f-]{36}");
    }
}

