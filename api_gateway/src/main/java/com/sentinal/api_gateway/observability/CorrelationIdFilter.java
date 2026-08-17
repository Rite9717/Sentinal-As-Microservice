package com.sentinal.api_gateway.observability;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;
import java.util.regex.Pattern;

@Component
public class CorrelationIdFilter implements GlobalFilter, Ordered {

    public static final String HEADER_NAME = "X-Correlation-ID";
    public static final String CONTEXT_KEY = "correlationId";

    private static final Logger log = LoggerFactory.getLogger(CorrelationIdFilter.class);
    private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9._:-]{1,128}");

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String correlationId = resolve(exchange.getRequest().getHeaders().getFirst(HEADER_NAME));
        long startedAt = System.nanoTime();

        ServerHttpRequest request = exchange.getRequest().mutate()
                .headers(headers -> headers.set(HEADER_NAME, correlationId))
                .build();
        ServerWebExchange correlatedExchange = exchange.mutate().request(request).build();
        correlatedExchange.getResponse().beforeCommit(() -> {
            // Downstream services return this header too; replace it at commit time to avoid duplicates.
            correlatedExchange.getResponse().getHeaders().set(HEADER_NAME, correlationId);
            return Mono.empty();
        });

        return chain.filter(correlatedExchange)
                .doFinally(signal -> logCompletion(correlatedExchange, correlationId, startedAt))
                .contextWrite(context -> context.put(CONTEXT_KEY, correlationId));
    }

    static String resolve(String candidate) {
        if (candidate != null && SAFE_ID.matcher(candidate.trim()).matches()) {
            return candidate.trim();
        }
        return UUID.randomUUID().toString();
    }

    private void logCompletion(ServerWebExchange exchange, String correlationId, long startedAt) {
        if (exchange.getRequest().getPath().value().startsWith("/actuator/")) {
            return;
        }
        HttpStatusCode status = exchange.getResponse().getStatusCode();
        long durationMs = (System.nanoTime() - startedAt) / 1_000_000;
        log.atInfo()
                .addKeyValue(CONTEXT_KEY, correlationId)
                .addKeyValue("httpMethod", exchange.getRequest().getMethod().name())
                .addKeyValue("httpPath", exchange.getRequest().getPath().value())
                .addKeyValue("httpStatus", status == null ? 0 : status.value())
                .addKeyValue("durationMs", durationMs)
                .log("Gateway request completed");
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
