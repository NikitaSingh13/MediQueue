package com.mediqueue.api_gateway.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.util.StringUtils;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

/**
 * Configures JWT validation for an external JWKS provider or local HS256
 * tokens.
 */
@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class JwtConfiguration {

    /**
     * Creates the decoder used by the authentication filter.
     * JWKS supports external identity providers; a local HS256 secret supports
     * development tokens without introducing an authentication service.
     *
     * @param properties externalized JWT settings
     * @return decoder matching the configured signing approach
     */
    @Bean
    public JwtDecoder jwtDecoder(JwtProperties properties) {

        if (StringUtils.hasText(properties.getJwkSetUri())) {
            return NimbusJwtDecoder
                    .withJwkSetUri(properties.getJwkSetUri())
                    .build();
        }

        if (StringUtils.hasText(properties.getSecret())) {
            byte[] secret = properties.getSecret()
                    .getBytes(StandardCharsets.UTF_8);

            if (secret.length < 32) {
                throw new IllegalStateException(
                        "JWT_SECRET must contain at least 32 bytes "
                                + "for HS256");
            }

            SecretKeySpec secretKey =
                    new SecretKeySpec(secret, "HmacSHA256");

            return NimbusJwtDecoder.withSecretKey(secretKey)
                    .macAlgorithm(MacAlgorithm.HS256)
                    .build();
        }

        return token -> {
            throw new IllegalStateException(
                    "JWT validation is not configured. "
                            + "Set JWT_JWK_SET_URI or JWT_SECRET.");
        };
    }
}
