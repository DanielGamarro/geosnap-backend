package com.geosnap.geosnapbackend.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * [REPOSITORIO - TABLA refresh_tokens] Gestiona los refresh tokens hasheados en PostgreSQL (creados en V3).
 *
 * Llamado por: AuthService durante login (save), refresh (findByTokenHash + revokeById / revokeAllForUser)
 * y logout (revokeById). Nunca guarda el token en texto plano, solo su hash SHA-256 de 64 caracteres hex.
 */
@Repository
public class RefreshTokenRepository {

    public record StoredRefreshToken(
            UUID id,
            UUID userId,
            Instant expiresAt,
            Instant revokedAt
    ) {
    }

    private final JdbcTemplate jdbcTemplate;

    public RefreshTokenRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void save(UUID userId, String tokenHash, Instant expiresAt) {
        jdbcTemplate.update("""
                INSERT INTO refresh_tokens (user_id, token_hash, expires_at)
                VALUES (?, ?, ?)
                """,
                userId,
                tokenHash,
                Timestamp.from(expiresAt)
        );
    }

    public Optional<StoredRefreshToken> findByTokenHash(String tokenHash) {
        List<StoredRefreshToken> results = jdbcTemplate.query("""
                SELECT id, user_id, expires_at, revoked_at
                FROM refresh_tokens
                WHERE token_hash = ?
                """,
                (rs, rowNum) -> {
                    Timestamp revoked = rs.getTimestamp("revoked_at");
                    return new StoredRefreshToken(
                            rs.getObject("id", UUID.class),
                            rs.getObject("user_id", UUID.class),
                            rs.getTimestamp("expires_at").toInstant(),
                            revoked != null ? revoked.toInstant() : null
                    );
                },
                tokenHash
        );
        return results.stream().findFirst();
    }

    // Revoca el token solo si aún no estaba revocado (protección atómica contra peticiones simultáneas).
    public boolean revokeById(UUID id, Instant revokedAt) {
        int updated = jdbcTemplate.update("""
                UPDATE refresh_tokens
                SET revoked_at = ?
                WHERE id = ?
                  AND revoked_at IS NULL
                """,
                Timestamp.from(revokedAt),
                id
        );
        return updated == 1;
    }

    // Revoca TODOS los refresh tokens activos de un usuario (usado cuando se detecta robo/reutilización o baja).
    public void revokeAllForUser(UUID userId, Instant revokedAt) {
        jdbcTemplate.update("""
                UPDATE refresh_tokens
                SET revoked_at = ?
                WHERE user_id = ?
                  AND revoked_at IS NULL
                """,
                Timestamp.from(revokedAt),
                userId
        );
    }
}
