package com.geosnap.geosnapbackend.service;

import org.springframework.stereotype.Service;

/**
 * [FICHAJE - PASO 3 (CÁLCULO GEOGRÁFICO)] Servicio de geofencing.
 *
 * Llamado por: AttendanceService al crear un fichaje.
 * Calcula la distancia en metros entre las coordenadas del móvil y las de WorkLocation usando
 * la fórmula de Haversine (distancia sobre la superficie curva de la Tierra).
 */
@Service
public class GeofencingService {

    private static final double EARTH_RADIUS_METERS = 6371000.0;

    /**
     * Calculates the distance in meters between two geographical coordinates using the Haversine formula.
     */
    public double calculateDistanceInMeters(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);

        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                        Math.sin(dLon / 2) * Math.sin(dLon / 2);

        double normalizedA = Math.min(1.0, Math.max(0.0, a));
        double c = 2 * Math.atan2(Math.sqrt(normalizedA), Math.sqrt(1 - normalizedA));

        return EARTH_RADIUS_METERS * c;
    }
}

