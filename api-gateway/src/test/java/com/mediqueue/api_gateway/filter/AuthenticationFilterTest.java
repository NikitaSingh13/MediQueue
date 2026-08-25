package com.mediqueue.api_gateway.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mediqueue.api_gateway.config.JwtProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Exercises JWT acceptance, rejection, and trusted-header behavior at the
 * gateway filter boundary.
 */
class AuthenticationFilterTest {

    private JwtDecoder jwtDecoder;
    private FilterChain filterChain;
    private AuthenticationFilter authenticationFilter;

    @BeforeEach
    void setUp() {
        jwtDecoder = mock(JwtDecoder.class);
        filterChain = mock(FilterChain.class);

        JwtProperties properties = new JwtProperties();
        properties.setUserIdClaim("sub");
        properties.setRoleClaim("roles");
        properties.setPublicPaths(List.of("/error", "/public/**"));

        authenticationFilter = new AuthenticationFilter(
                jwtDecoder,
                properties,
                new ObjectMapper()
        );
    }

    @Test
    void shouldForwardTrustedClaimsAndReplaceSpoofedHeaders()
            throws Exception {

        MockHttpServletRequest request =
                protectedRequest("valid-token");
        request.addHeader("X-User-Id", "spoofed-user");
        request.addHeader("X-User-Role", "spoofed-role");
        MockHttpServletResponse response =
                new MockHttpServletResponse();

        Jwt jwt = Jwt.withTokenValue("valid-token")
                .header("alg", "HS256")
                .subject("user-123")
                .claim("roles", List.of("DOCTOR", "ADMIN"))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();

        when(jwtDecoder.decode("valid-token")).thenReturn(jwt);

        authenticationFilter.doFilter(request, response, filterChain);

        ArgumentCaptor<ServletRequest> requestCaptor =
                ArgumentCaptor.forClass(ServletRequest.class);

        verify(filterChain).doFilter(
                requestCaptor.capture(),
                org.mockito.ArgumentMatchers.any(ServletResponse.class)
        );

        jakarta.servlet.http.HttpServletRequest forwardedRequest =
                (jakarta.servlet.http.HttpServletRequest)
                        requestCaptor.getValue();

        assertThat(forwardedRequest.getHeader("X-User-Id"))
                .isEqualTo("user-123");
        assertThat(forwardedRequest.getHeader("X-User-Role"))
                .isEqualTo("DOCTOR,ADMIN");
        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    void shouldAllowConfiguredPublicEndpoint() throws Exception {
        MockHttpServletRequest request =
                new MockHttpServletRequest("GET", "/public/status");
        MockHttpServletResponse response =
                new MockHttpServletResponse();

        authenticationFilter.doFilter(request, response, filterChain);

        verify(jwtDecoder, never()).decode(anyString());
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldReturnUnauthorizedWhenTokenIsMissing() throws Exception {
        MockHttpServletRequest request =
                new MockHttpServletRequest("GET", "/api/v1/patients");
        MockHttpServletResponse response =
                new MockHttpServletResponse();

        authenticationFilter.doFilter(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentType())
                .isEqualTo("application/json");
        assertThat(response.getContentAsString())
                .contains("Invalid or missing JWT token");
        verify(filterChain, never()).doFilter(
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any()
        );
    }

    @Test
    void shouldReturnUnauthorizedWhenTokenIsInvalid() throws Exception {
        MockHttpServletRequest request =
                protectedRequest("invalid-token");
        MockHttpServletResponse response =
                new MockHttpServletResponse();

        when(jwtDecoder.decode("invalid-token"))
                .thenThrow(new JwtException("Invalid signature"));

        authenticationFilter.doFilter(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(401);
        verify(filterChain, never()).doFilter(
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any()
        );
    }

    @Test
    void shouldReturnUnauthorizedWhenRequiredClaimIsMissing()
            throws Exception {

        MockHttpServletRequest request =
                protectedRequest("token-without-role");
        MockHttpServletResponse response =
                new MockHttpServletResponse();

        Jwt jwt = Jwt.withTokenValue("token-without-role")
                .header("alg", "HS256")
                .subject("user-123")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();

        when(jwtDecoder.decode("token-without-role")).thenReturn(jwt);

        authenticationFilter.doFilter(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(401);
        verify(filterChain, never()).doFilter(
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any()
        );
    }

    @Test
    void patientCannotElevateRoleOrChangeIdentityWithSpoofedHeaders()
            throws Exception {
        MockHttpServletRequest request = protectedRequest("patient-token");
        request.addHeader("X-User-Id", "LOCAL-ADMIN");
        request.addHeader("X-User-Role", "ADMIN");
        MockHttpServletResponse response = new MockHttpServletResponse();

        Jwt jwt = Jwt.withTokenValue("patient-token")
                .header("alg", "HS256")
                .subject("PAT-000001")
                .claim("roles", "PATIENT")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();
        when(jwtDecoder.decode("patient-token")).thenReturn(jwt);

        authenticationFilter.doFilter(request, response, filterChain);

        ArgumentCaptor<ServletRequest> requestCaptor =
                ArgumentCaptor.forClass(ServletRequest.class);
        verify(filterChain).doFilter(
                requestCaptor.capture(),
                org.mockito.ArgumentMatchers.any(ServletResponse.class));
        jakarta.servlet.http.HttpServletRequest forwarded =
                (jakarta.servlet.http.HttpServletRequest) requestCaptor.getValue();
        assertThat(forwarded.getHeader("X-User-Id"))
                .isEqualTo("PAT-000001");
        assertThat(forwarded.getHeader("X-User-Role"))
                .isEqualTo("PATIENT");
    }

    private MockHttpServletRequest protectedRequest(String token) {
        MockHttpServletRequest request =
                new MockHttpServletRequest("GET", "/api/v1/patients");
        request.addHeader(
                HttpHeaders.AUTHORIZATION,
                "Bearer " + token
        );
        return request;
    }
}
