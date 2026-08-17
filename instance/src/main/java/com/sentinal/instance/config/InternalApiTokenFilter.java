package com.sentinal.instance.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public class InternalApiTokenFilter extends OncePerRequestFilter
{
    private static final String INTERNAL_PATH_PREFIX = "/api/instances/internal/";
    private static final String INTERNAL_TOKEN_HEADER = "X-Internal-Token";

    private final byte[] expectedToken;

    public InternalApiTokenFilter(String internalApiToken)
    {
        if (!StringUtils.hasText(internalApiToken))
        {
            throw new IllegalStateException("sentinal.internal.api-token must be configured");
        }
        this.expectedToken = internalApiToken.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request)
    {
        return !request.getRequestURI().startsWith(INTERNAL_PATH_PREFIX);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException
    {
        String providedToken = request.getHeader(INTERNAL_TOKEN_HEADER);
        byte[] providedBytes = providedToken == null
                ? new byte[0]
                : providedToken.getBytes(StandardCharsets.UTF_8);

        if (!MessageDigest.isEqual(expectedToken, providedBytes))
        {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Invalid internal service credentials");
            return;
        }

        filterChain.doFilter(request, response);
    }
}
