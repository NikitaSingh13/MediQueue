package com.mediqueue.api_gateway.util;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

/**
 * Generates HS256 JWTs for local API Gateway testing.
 */
public final class JwtTokenGenerator {

    private static final String JWT_SECRET_ENVIRONMENT_VARIABLE =
            "JWT_SECRET";
    private static final int MINIMUM_SECRET_LENGTH_BYTES = 32;

    private JwtTokenGenerator() {
    }

    /**
     * Generates one-hour local tokens for each example MediQueue role.
     *
     * @param args unused command-line arguments
     * @throws Exception when Nimbus cannot sign a token
     */
    public static void main(String[] args) throws Exception {
        byte[] secret = readSecret();

        printToken(secret, "LOCAL-ADMIN", "ADMIN");
        printToken(secret, "LOCAL-DOCTOR", "DOCTOR");
        printToken(secret, "PAT-000001", "PATIENT");
        printToken(secret, "PAT-000002", "PATIENT");
    }

    private static byte[] readSecret() {
        String configuredSecret =
                "mediqueue-local-jwt-secret-must-be-at-least-32-bytes";

        if (configuredSecret == null || configuredSecret.isBlank()) {
            throw new IllegalStateException(
                    "JWT_SECRET environment variable is required.");
        }

        byte[] secret =
                configuredSecret.getBytes(StandardCharsets.UTF_8);

        if (secret.length < MINIMUM_SECRET_LENGTH_BYTES) {
            throw new IllegalStateException(
                    "JWT_SECRET must contain at least 32 bytes for HS256.");
        }

        return secret;
    }

    private static void printToken(byte[] secret,
                                   String subject,
                                   String role) throws Exception {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plus(1, ChronoUnit.HOURS);

        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(subject)
                .claim("role", role)
                .issueTime(Date.from(issuedAt))
                .expirationTime(Date.from(expiresAt))
                .build();

        SignedJWT signedJwt = new SignedJWT(
                new JWSHeader(JWSAlgorithm.HS256),
                claims);
        signedJwt.sign(new MACSigner(secret));

        System.out.printf(
                "%s token (subject=%s, role=%s):%n%s%n%n",
                role,
                subject,
                role,
                signedJwt.serialize());
    }
}
