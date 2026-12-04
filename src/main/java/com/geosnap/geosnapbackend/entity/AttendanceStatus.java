package com.geosnap.geosnapbackend.entity;

/**
 * [ENUM] Posibles estados de un fichaje guardado en la tabla attendance_records:
 * - VALID: pasó geofence y controles antifraude (responde HTTP 201).
 * - OUTSIDE_RADIUS: fuera del radio permitido (se guarda y responde HTTP 422).
 * - MOCK_LOCATION: el móvil detectó ubicación falsa/simulada (se guarda y responde HTTP 422).
 * - INVALID_CAPTURE: la captura de cámara en tiempo real no fue válida (se guarda y responde HTTP 422).
 */
public enum AttendanceStatus {
    VALID,
    OUTSIDE_RADIUS,
    MOCK_LOCATION,
    INVALID_CAPTURE
}
