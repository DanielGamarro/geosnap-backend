package com.geosnap.geosnapbackend.service;

import com.geosnap.geosnapbackend.dto.LoginRequest;
import com.geosnap.geosnapbackend.dto.TokenResponse;
import com.geosnap.geosnapbackend.entity.User;
import com.geosnap.geosnapbackend.repository.UserRepository;
import com.geosnap.geosnapbackend.security.LoginRateLimiter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * [LOGIN - PASO 2] Lógica de negocio de autenticación.
 *
 * Llamado por: AuthController.
 * Usa: UserRepository (buscar usuario), PasswordEncoder (verificar BCrypt) y JwtEncoder (firmar el JWT).
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final LoginRateLimiter loginRateLimiter;
    private final String issuer;
    private final Duration expiration;
    private final Clock clock;
    private final String dummyPasswordHash;

    @Autowired
    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtEncoder jwtEncoder,
            LoginRateLimiter loginRateLimiter,
            @Value("${geosnap.security.jwt.issuer}") String issuer,
            Duration jwtExpiration) {
        this(userRepository, passwordEncoder, jwtEncoder, loginRateLimiter, issuer, jwtExpiration, Clock.systemUTC());
    }

    AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtEncoder jwtEncoder,
            LoginRateLimiter loginRateLimiter,
            String issuer,
            Duration expiration,
            Clock clock) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.loginRateLimiter = loginRateLimiter;
        this.issuer = issuer;
        this.expiration = expiration;
        this.clock = clock;
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    // Transacción de solo lectura: aquí solo consultamos la tabla users, no modificamos datos.
    @Transactional(readOnly = true)
    public TokenResponse login(LoginRequest request, String clientIp) {
        // 0. Comprueba el límite de intentos antes de tocar BD o gastar CPU en BCrypt (si se excede -> HTTP 429).
        loginRateLimiter.assertAllowed(clientIp, request.email());

        // 1. Busca el usuario por email (ignorando mayúsculas/minúsculas).
        User user = userRepository.findByEmailIgnoreCase(request.email()).orElse(null);
        // 2. Comprueba la contraseña con BCrypt (usa dummyPasswordHash si el usuario no existe para igualar tiempos).
        boolean withinBcryptByteLimit = request.password().getBytes(StandardCharsets.UTF_8).length <= 72;
        String passwordHash = user == null || !withinBcryptByteLimit
                ? dummyPasswordHash
                : user.getPasswordHash();
        boolean passwordMatches = passwordEncoder.matches(
                withinBcryptByteLimit ? request.password() : "invalid-password",
                passwordHash
        );
        // 3. Si no existe, está inactivo o la contraseña falla -> registra el fallo y lanza HTTP 401 Unauthorized.
        if (user == null || !user.isActive() || !passwordMatches) {
            loginRateLimiter.recordFailure(clientIp, request.email());
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
        }

        // 4. Login válido: limpia los fallos previos y genera el JWT firmado (duración: 15 minutos).
        loginRateLimiter.reset(clientIp, request.email());
        Instant issuedAt = clock.instant();
        Instant expiresAt = issuedAt.plus(expiration);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .subject(user.getId().toString())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();

        return new TokenResponse(token, "Bearer", expiration.toSeconds());
    }
}
