package com.mediqueue.api_gateway.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mediqueue.api_gateway.config.JwtProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Validates JWTs at the API Gateway and forwards trusted identity headers.
 */
@Component
public class AuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log =
            LoggerFactory.getLogger(AuthenticationFilter.class);
    private static final String BEARER_PREFIX = "Bearer ";
    private static final String USER_ID_HEADER = "X-User-Id";
    private static final String USER_ROLE_HEADER = "X-User-Role";

    /** Validates token signatures and standard time claims. */
    private final JwtDecoder jwtDecoder;
    /** Supplies configurable claim names and public paths. */
    private final JwtProperties jwtProperties;
    /** Serializes consistent unauthorized responses as JSON. */
    private final ObjectMapper objectMapper;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    /**
     * Creates the gateway filter with its validation and serialization dependencies.
     */
    public AuthenticationFilter(JwtDecoder jwtDecoder,
                                JwtProperties jwtProperties,
                                ObjectMapper objectMapper) {
        this.jwtDecoder = jwtDecoder;
        this.jwtProperties = jwtProperties;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return jwtProperties.getPublicPaths()
                .stream()
                .anyMatch(path ->
                        pathMatcher.match(path, request.getRequestURI()));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        TrustedHeadersRequest trustedRequest;

        try {
            String token = extractToken(request);
            Jwt jwt = jwtDecoder.decode(token);
            String userId = requiredClaim(
                    jwt,
                    jwtProperties.getUserIdClaim());
            String role = requiredRoleClaim(
                    jwt,
                    jwtProperties.getRoleClaim());

            trustedRequest =
                    new TrustedHeadersRequest(request, userId, role);
        } catch (Exception exception) {
            log.debug("JWT validation failed: {}",
                    exception.getMessage());
            writeUnauthorizedResponse(response);
            return;
        }

        filterChain.doFilter(trustedRequest, response);
    }

    private String extractToken(HttpServletRequest request) {
        String authorization =
                request.getHeader(HttpHeaders.AUTHORIZATION);

        if (!StringUtils.hasText(authorization)
                || !authorization.regionMatches(
                true,
                0,
                BEARER_PREFIX,
                0,
                BEARER_PREFIX.length())) {
            throw new IllegalArgumentException(
                    "A Bearer token is required");
        }

        String token =
                authorization.substring(BEARER_PREFIX.length()).trim();

        if (!StringUtils.hasText(token)) {
            throw new IllegalArgumentException(
                    "A Bearer token is required");
        }

        return token;
    }

    private String requiredClaim(Jwt jwt, String claimName) {
        Object value = jwt.getClaims().get(claimName);

        if (value == null
                || !StringUtils.hasText(value.toString())) {
            throw new IllegalArgumentException(
                    "Required JWT claim is missing: " + claimName);
        }

        return value.toString();
    }

    private String requiredRoleClaim(Jwt jwt, String claimName) {
        Object value = jwt.getClaims().get(claimName);

        if (value instanceof Collection<?> roles) {
            String joinedRoles = roles.stream()
                    .map(Object::toString)
                    .filter(StringUtils::hasText)
                    .reduce((left, right) -> left + "," + right)
                    .orElse("");

            if (StringUtils.hasText(joinedRoles)) {
                return joinedRoles;
            }
        }

        return requiredClaim(jwt, claimName);
    }

    private void writeUnauthorizedResponse(
            HttpServletResponse response) throws IOException {

        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);

        Map<String, Object> body = Map.of(
                "timestamp", Instant.now().toString(),
                "status", HttpStatus.UNAUTHORIZED.value(),
                "error", HttpStatus.UNAUTHORIZED.getReasonPhrase(),
                "message", "Invalid or missing JWT token"
        );

        objectMapper.writeValue(response.getOutputStream(), body);
    }

    /**
     * Replaces client-provided identity headers with validated JWT claims.
     * This prevents callers from spoofing downstream identity headers.
     */
    private static final class TrustedHeadersRequest
            extends HttpServletRequestWrapper {

        private final Map<String, String> trustedHeaders;

        private TrustedHeadersRequest(HttpServletRequest request,
                                      String userId,
                                      String role) {
            super(request);
            trustedHeaders = Map.of(
                    USER_ID_HEADER, userId,
                    USER_ROLE_HEADER, role
            );
        }

        /**
         * Returns trusted JWT-derived values for protected identity headers.
         */
        @Override
        public String getHeader(String name) {
            String trustedValue = getTrustedValue(name);

            if (trustedValue != null) {
                return trustedValue;
            }

            return super.getHeader(name);
        }

        /**
         * Exposes a trusted identity header as a single-value enumeration.
         */
        @Override
        public Enumeration<String> getHeaders(String name) {
            String trustedValue = getTrustedValue(name);

            if (trustedValue != null) {
                return Collections.enumeration(
                        List.of(trustedValue));
            }

            return super.getHeaders(name);
        }

        /**
         * Removes spoofed identity names and advertises the trusted replacements.
         */
        @Override
        public Enumeration<String> getHeaderNames() {
            Set<String> names = new LinkedHashSet<>();
            Enumeration<String> originalNames =
                    super.getHeaderNames();

            if (originalNames != null) {
                while (originalNames.hasMoreElements()) {
                    String name = originalNames.nextElement();

                    if (!isTrustedHeader(name)) {
                        names.add(name);
                    }
                }
            }

            names.addAll(trustedHeaders.keySet());
            return Collections.enumeration(
                    new ArrayList<>(names));
        }

        private String getTrustedValue(String name) {
            return trustedHeaders.entrySet()
                    .stream()
                    .filter(entry ->
                            entry.getKey().equalsIgnoreCase(name))
                    .map(Map.Entry::getValue)
                    .findFirst()
                    .orElse(null);
        }

        private boolean isTrustedHeader(String name) {
            return trustedHeaders.keySet()
                    .stream()
                    .anyMatch(header ->
                            header.equalsIgnoreCase(name));
        }
    }
}
