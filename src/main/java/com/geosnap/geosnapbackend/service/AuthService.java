package com.geosnap.geosnapbackend.service;

import com.geosnap.geosnapbackend.dto.LoginRequest;
import com.geosnap.geosnapbackend.dto.RefreshTokenRequest;
import com.geosnap.geosnapbackend.dto.TokenResponse;
import com.geosnap.geosnapbackend.entity.User;
import com.geosnap.geosnapbackend.repository.RefreshTokenRepository;
import com.geosnap.geosnapbackend.repository.RefreshTokenRepository.StoredRefreshToken;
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

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

/**
 * [AUTENTICACIÓN - PASO 2] Lógica de negocio de login, renovación de JWT (refresh) y cierre de sesión (logout).
 *
 * Llamado por: AuthController.
 * Usa: UserRepository, RefreshTokenRepository, PasswordEncoder (BCrypt), JwtEncoder y LoginRateLimiter.
 */
@Service
public class AuthService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final LoginRateLimiter loginRateLimiter;
    private final String issuer;
    private final Duration expiration;
    private final Duration refreshExpiration;
    private final Clock clock;
    private final String dummyPasswordHash;

    @Autowired
    public AuthService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtEncoder jwtEncoder,
            LoginRateLimiter loginRateLimiter,
            @Value("${geosnap.security.jwt.issuer}") String issuer,
            Duration jwtExpiration,
            @Value("${geosnap.security.jwt.refresh-expiration:P7D}") Duration refreshExpiration) {
        this(userRepository, refreshTokenRepository, passwordEncoder, jwtEncoder,
                loginRateLimiter, issuer, jwtExpiration, refreshExpiration, Clock.systemUTC());
    }

    AuthService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtEncoder jwtEncoder,
            LoginRateLimiter loginRateLimiter,
            String issuer,
            Duration expiration,
            Duration refreshExpiration,
            Clock clock) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.loginRateLimiter = loginRateLimiter;
        this.issuer = issuer;
        this.expiration = expiration;
        this.refreshExpiration = refreshExpiration;
        this.clock = clock;
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    // Transacción de escritura porque al hacer login correcto guardamos el hash del refresh token en PostgreSQL.
    @Transactional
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

        // 4. Login válido: limpia los fallos previos y emite JWT (15 min) + refresh token rotatorio (7 días).
        loginRateLimiter.reset(clientIp, request.email());
        return issueTokenPair(user.getId());
    }

    /**
     * [REFRESH] Intercambia un refresh token válido por un JWT nuevo + un refresh token nuevo (rotación).
     *
     * IMPORTANTE: noRollbackFor = ResponseStatusException.class garantiza que, si detectamos reutilización
     * de un token ya revocado (posible robo), la revocación de TODOS los tokens del usuario SÍ se guarde
     * en PostgreSQL aunque lancemos HTTP 401.
     */
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public TokenResponse refresh(RefreshTokenRequest request) {
        Instant now = clock.instant();
        String tokenHash = sha256Hex(request.refreshToken());
        StoredRefreshToken stored = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token."));

        // Defensa contra robo: si alguien intenta reutilizar un token que ya fue rotado o revocado,
        // revocamos TODAS las sesiones activas de ese usuario para expulsar al atacante.
        if (stored.revokedAt() != null) {
            refreshTokenRepository.revokeAllForUser(stored.userId(), now);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token was already used or revoked.");
        }

        // Si el refresh token caducó, lo marcamos revocado y pedimos nuevo login.
        if (!stored.expiresAt().isAfter(now)) {
            refreshTokenRepository.revokeById(stored.id(), now);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token has expired.");
        }

        // Si el usuario fue desactivado en la empresa, revocamos todos sus tokens y denegamos el acceso.
        User user = userRepository.findById(stored.userId()).filter(User::isActive).orElse(null);
        if (user == null) {
            refreshTokenRepository.revokeAllForUser(stored.userId(), now);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User is inactive or unknown.");
        }

        // Rotación atómica: revocamos el token usado antes de emitir el nuevo par.
        if (!refreshTokenRepository.revokeById(stored.id(), now)) {
            refreshTokenRepository.revokeAllForUser(stored.userId(), now);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token was already used.");
        }

        return issueTokenPair(user.getId());
    }

    // [LOGOUT] Revoca el refresh token recibido en PostgreSQL (idempotente: no revela si el token existía).
    @Transactional
    public void logout(RefreshTokenRequest request) {
        String tokenHash = sha256Hex(request.refreshToken());
        refreshTokenRepository.findByTokenHash(tokenHash)
                .ifPresent(stored -> refreshTokenRepository.revokeById(stored.id(), clock.instant()));
    }

    // Genera un JWT firmado (15 min) + un refresh token aleatorio cuyo hash SHA-256 se guarda en PostgreSQL.
    private TokenResponse issueTokenPair(UUID userId) {
        Instant issuedAt = clock.instant();
        Instant expiresAt = issuedAt.plus(expiration);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .subject(userId.toString())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String accessToken = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();

        String rawRefreshToken = generateOpaqueToken();
        refreshTokenRepository.save(userId, sha256Hex(rawRefreshToken), issuedAt.plus(refreshExpiration));

        return new TokenResponse(
                accessToken,
                "Bearer",
                expiration.toSeconds(),
                rawRefreshToken,
                refreshExpiration.toSeconds()
        );
    }

    private String generateOpaqueToken() {
        byte[] randomBytes = new byte[32];
        SECURE_RANDOM.nextBytes(randomBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
    }

    static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 algorithm not available.", exception);
        }
    }
}
