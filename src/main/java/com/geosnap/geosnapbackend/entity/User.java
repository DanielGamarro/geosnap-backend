package com.geosnap.geosnapbackend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

/**
 * [ENTIDAD - TABLA users] Representa una fila de la tabla 'users' en PostgreSQL.
 *
 * Usada por: UserRepository (en AuthService para el login y en AttendanceService para comprobar que sigue activo).
 * El constructor protected sin argumentos es obligatorio para que JPA/Hibernate reconstruya objetos al leer de BD.
 */
@Entity
@Table(name = "users")
public class User {

    @Id
    private UUID id;

    @Column(name = "email", nullable = false, length = 255)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "active", nullable = false)
    private boolean active;

    protected User() {
    }

    public UUID getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public boolean isActive() {
        return active;
    }
}
