package com.geosnap.geosnapbackend.security;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Tests unitarios para LoginRateLimiter:
 * comprueban el bloqueo tras superar el máximo de intentos fallidos (HTTP 429),
 * el desbloqueo automático al pasar la ventana de tiempo y el reseteo tras un login correcto.
 */
class LoginRateLimiterTests {

    @Test
    void blocksAfterMaxFailedAttemptsAndAllowsAgainAfterWindowExpires() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-10T10:00:00Z"));
        LoginRateLimiter limiter = new LoginRateLimiter(3, Duration.ofMinutes(1), clock);

        for (int i = 0; i < 3; i++) {
            assertDoesNotThrow(() -> limiter.assertAllowed("127.0.0.1", "dev@geosnap.local"));
            limiter.recordFailure("127.0.0.1", "dev@geosnap.local");
        }

        // El 4º intento dentro del mismo minuto debe bloquearse con HTTP 429.
        ResponseStatusException tooMany = assertThrows(
                ResponseStatusException.class,
                () -> limiter.assertAllowed("127.0.0.1", "DEV@GEOSNAP.LOCAL")
        );
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, tooMany.getStatusCode());

        // Otra IP u otro email no queda bloqueado.
        assertDoesNotThrow(() -> limiter.assertAllowed("10.0.0.2", "dev@geosnap.local"));

        // Al avanzar 61 segundos, la ventana expira y se vuelve a permitir intentar.
        clock.advance(Duration.ofSeconds(61));
        assertDoesNotThrow(() -> limiter.assertAllowed("127.0.0.1", "dev@geosnap.local"));
    }

    @Test
    void resetsFailedAttemptsAfterSuccessfulLogin() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-10T10:00:00Z"));
        LoginRateLimiter limiter = new LoginRateLimiter(2, Duration.ofMinutes(1), clock);

        limiter.recordFailure("127.0.0.1", "dev@geosnap.local");
        limiter.recordFailure("127.0.0.1", "dev@geosnap.local");
        assertThrows(ResponseStatusException.class, () -> limiter.assertAllowed("127.0.0.1", "dev@geosnap.local"));

        limiter.reset("127.0.0.1", "dev@geosnap.local");
        assertDoesNotThrow(() -> limiter.assertAllowed("127.0.0.1", "dev@geosnap.local"));
    }

    private static final class MutableClock extends Clock {
        private Instant current;

        private MutableClock(Instant initial) {
            this.current = initial;
        }

        void advance(Duration duration) {
            this.current = this.current.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }
}
