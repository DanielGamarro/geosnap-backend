package com.geosnap.geosnapbackend.service;

import com.geosnap.geosnapbackend.dto.RefreshTokenRequest;
import com.geosnap.geosnapbackend.dto.TokenResponse;
import com.geosnap.geosnapbackend.entity.User;
import com.geosnap.geosnapbackend.repository.RefreshTokenRepository;
import com.geosnap.geosnapbackend.repository.RefreshTokenRepository.StoredRefreshToken;
import com.geosnap.geosnapbackend.repository.UserRepository;
import com.geosnap.geosnapbackend.security.LoginRateLimiter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests unitarios de refresh tokens en AuthService:
 * rotación normal, detección de reutilización (robo), caducidad y logout.
 */
class AuthServiceRefreshTokenTests {

    private static final Instant NOW = Instant.parse("2026-12-14T10:00:00Z");

    private UserRepository userRepository;
    private RefreshTokenRepository refreshTokenRepository;
    private JwtEncoder jwtEncoder;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        refreshTokenRepository = mock(RefreshTokenRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        when(passwordEncoder.encode(anyString())).thenReturn("$2a$10$dummy");
        jwtEncoder = mock(JwtEncoder.class);
        LoginRateLimiter rateLimiter = mock(LoginRateLimiter.class);

        authService = new AuthService(
                userRepository,
                refreshTokenRepository,
                passwordEncoder,
                jwtEncoder,
                rateLimiter,
                "geosnap-api",
                Duration.ofMinutes(15),
                Duration.ofDays(7),
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void rotatesRefreshTokenAndIssuesNewJwtForActiveUser() {
        UUID userId = UUID.randomUUID();
        UUID tokenId = UUID.randomUUID();
        String rawOldToken = "old-refresh-token-value";
        String oldHash = AuthService.sha256Hex(rawOldToken);

        StoredRefreshToken stored = new StoredRefreshToken(tokenId, userId, NOW.plus(Duration.ofDays(3)), null);
        when(refreshTokenRepository.findByTokenHash(oldHash)).thenReturn(Optional.of(stored));
        when(refreshTokenRepository.revokeById(tokenId, NOW)).thenReturn(true);

        User activeUser = mock(User.class);
        when(activeUser.getId()).thenReturn(userId);
        when(activeUser.isActive()).thenReturn(true);
        when(userRepository.findById(userId)).thenReturn(Optional.of(activeUser));

        Jwt fakeJwt = mock(Jwt.class);
        when(fakeJwt.getTokenValue()).thenReturn("new.jwt.token");
        when(jwtEncoder.encode(any())).thenReturn(fakeJwt);

        TokenResponse response = authService.refresh(new RefreshTokenRequest(rawOldToken));

        assertEquals("new.jwt.token", response.accessToken());
        assertEquals("Bearer", response.tokenType());
        assertEquals(900, response.expiresInSeconds());
        assertNotNull(response.refreshToken());
        assertNotEquals(rawOldToken, response.refreshToken());
        assertEquals(Duration.ofDays(7).toSeconds(), response.refreshExpiresInSeconds());

        verify(refreshTokenRepository).revokeById(tokenId, NOW);
        verify(refreshTokenRepository).save(eq(userId), anyString(), eq(NOW.plus(Duration.ofDays(7))));
    }

    @Test
    void revokesAllUserTokensWhenAlreadyRevokedTokenIsReused() {
        UUID userId = UUID.randomUUID();
        UUID tokenId = UUID.randomUUID();
        String reusedToken = "stolen-reused-token";
        String hash = AuthService.sha256Hex(reusedToken);

        StoredRefreshToken alreadyRevoked = new StoredRefreshToken(
                tokenId, userId, NOW.plus(Duration.ofDays(3)), NOW.minusSeconds(60)
        );
        when(refreshTokenRepository.findByTokenHash(hash)).thenReturn(Optional.of(alreadyRevoked));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> authService.refresh(new RefreshTokenRequest(reusedToken))
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
        verify(refreshTokenRepository).revokeAllForUser(userId, NOW);
    }

    @Test
    void rejectsExpiredRefreshToken() {
        UUID userId = UUID.randomUUID();
        UUID tokenId = UUID.randomUUID();
        String expiredToken = "expired-refresh-token";
        String hash = AuthService.sha256Hex(expiredToken);

        StoredRefreshToken expired = new StoredRefreshToken(
                tokenId, userId, NOW.minusSeconds(10), null
        );
        when(refreshTokenRepository.findByTokenHash(hash)).thenReturn(Optional.of(expired));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> authService.refresh(new RefreshTokenRequest(expiredToken))
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
        verify(refreshTokenRepository).revokeById(tokenId, NOW);
    }

    @Test
    void logoutRevokesStoredRefreshToken() {
        UUID userId = UUID.randomUUID();
        UUID tokenId = UUID.randomUUID();
        String rawToken = "logout-refresh-token";
        String hash = AuthService.sha256Hex(rawToken);

        StoredRefreshToken stored = new StoredRefreshToken(tokenId, userId, NOW.plus(Duration.ofDays(5)), null);
        when(refreshTokenRepository.findByTokenHash(hash)).thenReturn(Optional.of(stored));

        authService.logout(new RefreshTokenRequest(rawToken));

        verify(refreshTokenRepository).revokeById(tokenId, NOW);
    }
}
