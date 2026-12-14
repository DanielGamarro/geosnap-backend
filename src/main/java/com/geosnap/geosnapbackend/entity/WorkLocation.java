package com.geosnap.geosnapbackend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

/**
 * [ENTIDAD - TABLA work_locations] Representa una sede o ubicación laboral con sus coordenadas y radio permitido.
 *
 * Usada por: WorkLocationRepository, AttendanceService (para calcular geofence) y WorkLocationService (para crear nuevas sedes).
 */
@Entity
@Table(name = "work_locations")
public class WorkLocation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "company_id", nullable = false)
    private UUID companyId;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "latitude", nullable = false)
    private double latitude;

    @Column(name = "longitude", nullable = false)
    private double longitude;

    @Column(name = "radius_meters", nullable = false)
    private int radiusMeters;

    @Column(name = "active", nullable = false)
    private boolean active;

    protected WorkLocation() {
    }

    public static WorkLocation create(
            UUID companyId,
            String name,
            double latitude,
            double longitude,
            int radiusMeters) {
        WorkLocation location = new WorkLocation();
        location.companyId = companyId;
        location.name = name.trim();
        location.latitude = latitude;
        location.longitude = longitude;
        location.radiusMeters = radiusMeters;
        location.active = true;
        return location;
    }

    public UUID getId() {
        return id;
    }

    public UUID getCompanyId() {
        return companyId;
    }

    public String getName() {
        return name;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public int getRadiusMeters() {
        return radiusMeters;
    }

    public boolean isActive() {
        return active;
    }
}
