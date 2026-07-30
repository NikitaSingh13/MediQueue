package com.mediqueue.api_gateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * External JWT provider and claim configuration.
 */
@ConfigurationProperties(prefix = "security.jwt")
public class JwtProperties {

    /** Endpoint containing an external provider's public signing keys. */
    private String jwkSetUri;
    /** Local shared secret used only for HS256 token validation. */
    private String secret;
    /** Claim copied into the trusted user ID header. */
    private String userIdClaim = "sub";
    /** Claim copied into the trusted role header. */
    private String roleClaim = "role";
    /** Paths that intentionally bypass JWT validation. */
    private List<String> publicPaths = new ArrayList<>();

    /** @return configured JWKS endpoint */
    public String getJwkSetUri() {
        return jwkSetUri;
    }

    /** @param jwkSetUri configured JWKS endpoint */
    public void setJwkSetUri(String jwkSetUri) {
        this.jwkSetUri = jwkSetUri;
    }

    /** @return local HS256 secret */
    public String getSecret() {
        return secret;
    }

    /** @param secret local HS256 secret */
    public void setSecret(String secret) {
        this.secret = secret;
    }

    /** @return JWT claim used as user identity */
    public String getUserIdClaim() {
        return userIdClaim;
    }

    /** @param userIdClaim JWT claim used as user identity */
    public void setUserIdClaim(String userIdClaim) {
        this.userIdClaim = userIdClaim;
    }

    /** @return JWT claim used as the user role */
    public String getRoleClaim() {
        return roleClaim;
    }

    /** @param roleClaim JWT claim used as the user role */
    public void setRoleClaim(String roleClaim) {
        this.roleClaim = roleClaim;
    }

    /** @return paths excluded from authentication */
    public List<String> getPublicPaths() {
        return publicPaths;
    }

    /** @param publicPaths paths excluded from authentication */
    public void setPublicPaths(List<String> publicPaths) {
        this.publicPaths = publicPaths;
    }
}
