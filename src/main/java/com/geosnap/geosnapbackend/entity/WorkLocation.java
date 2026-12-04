package com.geosnap.geosnapbackend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

/**
 * [ENTIDAD - TABLA work_locations] Representa una sede o ubicación laboral con sus coordenadas y radio permitido.
 *
 * Usada por: WorkLocationRepository y AttendanceService para pasar latitud, longitud y radiusMeters a GeofencingService.
 */
@Entity
@Table(name = "work_locations")
public class WorkLocation {

    @Id
    private UUID id;

    @Column(name = "company_id", nullable = false)
    private UUID companyId;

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

    public UUID getId() {
        return id;
    }

    public UUID getCompanyId() {
        return companyId;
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
}
