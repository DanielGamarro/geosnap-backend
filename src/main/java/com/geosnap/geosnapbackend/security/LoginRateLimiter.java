package com.geosnap.geosnapbackend.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/**
 * [LOGIN - PROTECCIÓN CONTRA FUERZA BRUTA] Limita intentos fallidos seguidos de inicio de sesión.
 *
 * Llamado por: AuthService antes de comprobar BCrypt (assertAllowed) y tras el resultado (recordFailure / reset).
 * Regla por defecto: máximo 5 intentos fallidos en una ventana de 1 minuto por cada pareja (IP + email).
 * Si se supera el límite, lanza HTTP 429 Too Many Requests (que GlobalExceptionHandler convierte en JSON limpio).
 *
 * Nota de arquitectura (útil para el TFG): esta implementación guarda los contadores en memoria local
 * (ConcurrentHashMap). En producción con varias instancias del backend en paralelo se movería a Redis.
 */
@Component
public class LoginRateLimiter {

    private final int maxFailedAttempts;
    private final Duration window;
    private final Clock clock;
    private final ConcurrentHashMap<String, Deque<Instant>> attemptsByKey = new ConcurrentHashMap<>();

    @Autowired
    public LoginRateLimiter(
            @Value("${geosnap.security.login.rate-limit.max-attempts:5}") int maxFailedAttempts,
            @Value("${geosnap.security.login.rate-limit.window:PT1M}") Duration window) {
        this(maxFailedAttempts, window, Clock.systemUTC());
    }

    LoginRateLimiter(int maxFailedAttempts, Duration window, Clock clock) {
        this.maxFailedAttempts = maxFailedAttempts;
        this.window = window;
        this.clock = clock;
    }

    // Comprueba antes de gastar CPU en BCrypt si esa IP + email ya superó el límite de fallos recientes.
    public void assertAllowed(String clientIp, String email) {
        String key = buildKey(clientIp, email);
        Deque<Instant> timestamps = attemptsByKey.get(key);
        if (timestamps == null) {
            return;
        }
        Instant cutoff = clock.instant().minus(window);
        synchronized (timestamps) {
            pruneExpired(timestamps, cutoff);
            if (timestamps.size() >= maxFailedAttempts) {
                throw new ResponseStatusException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "Too many failed login attempts. Please try again later."
                );
            }
        }
    }

    // Registra la hora de un intento fallido de login.
    public void recordFailure(String clientIp, String email) {
        String key = buildKey(clientIp, email);
        Instant now = clock.instant();
        Instant cutoff = now.minus(window);
        Deque<Instant> timestamps = attemptsByKey.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (timestamps) {
            pruneExpired(timestamps, cutoff);
            timestamps.addLast(now);
        }
    }

    // Limpia los intentos fallidos cuando el usuario logra iniciar sesión correctamente.
    public void reset(String clientIp, String email) {
        attemptsByKey.remove(buildKey(clientIp, email));
    }

    // Elimina de la cola los intentos más antiguos que la ventana de tiempo (ej. hace más de 1 minuto).
    private void pruneExpired(Deque<Instant> timestamps, Instant cutoff) {
        while (!timestamps.isEmpty() && !timestamps.peekFirst().isAfter(cutoff)) {
            timestamps.removeFirst();
        }
    }

    private String buildKey(String clientIp, String email) {
        String safeIp = clientIp == null ? "unknown" : clientIp.trim();
        String safeEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        return safeIp + "|" + safeEmail;
    }
}
