package com.geosnap.geosnapbackend.entity;

/**
 * [ENUM] Posibles resultados del geofence de un fichaje:
 * - VALID: dentro del radio permitido (responde HTTP 201).
 * - OUTSIDE_RADIUS: fuera del radio permitido (se guarda igual y responde HTTP 422).
 */
public enum AttendanceStatus {
    VALID,
    OUTSIDE_RADIUS
}
