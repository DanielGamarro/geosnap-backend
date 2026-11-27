package com.geosnap.geosnapbackend.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeofencingServiceTests {

    private final GeofencingService geofencingService = new GeofencingService();

    @Test
    void calculatesZeroDistanceForIdenticalCoordinates() {
        assertEquals(0.0, geofencingService.calculateDistanceInMeters(37.0, -5.0, 37.0, -5.0));
    }

    @Test
    void calculatesKnownDistanceInMeters() {
        double distance = geofencingService.calculateDistanceInMeters(0.0, 0.0, 0.0, 1.0);

        assertEquals(111_195, Math.round(distance));
    }

    @Test
    void returnsFiniteDistanceForAntipodalCoordinates() {
        double distance = geofencingService.calculateDistanceInMeters(0.0, 0.0, 0.0, 180.0);

        assertTrue(Double.isFinite(distance));
        assertTrue(distance > 20_000_000);
    }
}
