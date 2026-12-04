package com.geosnap.geosnapbackend.controller;

import com.geosnap.geosnapbackend.dto.AttendanceRequest;
import com.geosnap.geosnapbackend.entity.AttendanceType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AttendanceControllerValidationTests {

    private LocalValidatorFactoryBean validator;

    @BeforeEach
    void setUp() {
        validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
    }

    @AfterEach
    void tearDown() {
        validator.close();
    }

    @Test
    void attendanceRequestAcceptsValidCoordinatesAndRequiredFields() {
        AttendanceRequest request = new AttendanceRequest(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "offline-request-1",
                AttendanceType.CHECK_IN,
                Instant.now(),
                37.2831,
                -5.9250,
                4.5,
                false,
                true
        );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void attendanceRequestRejectsMissingFieldsAndCoordinatesOutsideValidRanges() {
        AttendanceRequest request = new AttendanceRequest(
                null,
                null,
                " ",
                null,
                null,
                91.0,
                -181.0,
                -1.0,
                null,
                null
        );

        assertFalse(validator.validate(request).isEmpty());
    }
}
