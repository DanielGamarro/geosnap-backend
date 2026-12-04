package com.geosnap.geosnapbackend.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.time.Duration;
import java.util.Base64;

/**
 * [ARRANQUE - PASO 2] Configuración de las claves y herramientas para tokens JWT.
 *
 * Se ejecuta al arrancar la app. Prepara:
 * - SecretKey: valida que JWT_SECRET (en .env) sea Base64 válido de al menos 32 bytes; si no, la app no arranca.
 * - JwtEncoder: lo usa AuthService para FIRMAR tokens nuevos al hacer login.
 * - JwtDecoder: lo usa Spring Security para VERIFICAR tokens entrantes en rutas protegidas (como /api/v1/attendance).
 * - Duration: duración del token (15 minutos según application.properties).
 */
@Configuration
public class JwtConfiguration {

    // Decodifica la clave secreta JWT_SECRET para firmar/verificar con HmacSHA256.
    @Bean
    SecretKey jwtSecretKey(@Value("${geosnap.security.jwt.secret}") String encodedSecret) {
        byte[] secret;
        try {
            secret = Base64.getDecoder().decode(encodedSecret);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("JWT_SECRET must be a valid Base64-encoded value.", exception);
        }
        if (secret.length < 32) {
            throw new IllegalStateException("JWT_SECRET must decode to at least 32 bytes.");
        }
        return new SecretKeySpec(secret, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSecretKey));
    }

    @Bean
    JwtDecoder jwtDecoder(
            SecretKey jwtSecretKey,
            @Value("${geosnap.security.jwt.issuer}") String issuer) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSecretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(issuer));
        return decoder;
    }

    @Bean
    Duration jwtExpiration(@Value("${geosnap.security.jwt.expiration}") Duration expiration) {
        if (expiration.getSeconds() < 1) {
            throw new IllegalStateException("JWT expiration must be at least one second.");
        }
        return expiration;
    }
}
