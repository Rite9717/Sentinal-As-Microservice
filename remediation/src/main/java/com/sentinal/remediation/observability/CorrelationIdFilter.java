package com.sentinal.remediation.observability;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

    public static final String HEADER_NAME = "X-Correlation-ID";
    public static final String MDC_KEY = "correlationId";

    private static final Logger log = LoggerFactory.getLogger(CorrelationIdFilter.class);
    private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9._:-]{1,128}");

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String correlationId = resolve(request.getHeader(HEADER_NAME));
        long startedAt = System.nanoTime();

        response.setHeader(HEADER_NAME, correlationId);
        request.setAttribute(MDC_KEY, correlationId);
        MDC.put(MDC_KEY, correlationId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            if (!isManagementRequest(request.getRequestURI())) {
                long durationMs = (System.nanoTime() - startedAt) / 1_000_000;
                log.atInfo()
                        .addKeyValue("httpMethod", request.getMethod())
                        .addKeyValue("httpPath", request.getRequestURI())
                        .addKeyValue("httpStatus", response.getStatus())
                        .addKeyValue("durationMs", durationMs)
                        .log("HTTP request completed");
            }
            MDC.remove(MDC_KEY);
        }
    }

    static String resolve(String candidate) {
        if (candidate != null && SAFE_ID.matcher(candidate.trim()).matches()) {
            return candidate.trim();
        }
        return UUID.randomUUID().toString();
    }

    private boolean isManagementRequest(String path) {
        return path != null && path.startsWith("/actuator/");
    }
}
