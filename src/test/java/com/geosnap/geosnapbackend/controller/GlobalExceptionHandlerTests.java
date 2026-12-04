package com.geosnap.geosnapbackend.controller;

import com.geosnap.geosnapbackend.dto.ApiErrorResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests unitarios para GlobalExceptionHandler: comprueban que las excepciones se convierten
 * en respuestas JSON uniformes (ApiErrorResponse) con el código HTTP y la ruta correctos.
 */
class GlobalExceptionHandlerTests {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void formatsResponseStatusExceptionAsStructuredJsonError() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        ResponseStatusException exception = new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Invalid email or password."
        );

        ResponseEntity<ApiErrorResponse> response = handler.handleResponseStatus(exception, request);

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        ApiErrorResponse body = response.getBody();
        assertNotNull(body);
        assertEquals(401, body.status());
        assertEquals("Unauthorized", body.error());
        assertEquals("Invalid email or password.", body.message());
        assertEquals("/api/v1/auth/login", body.path());
        assertTrue(body.fieldErrors().isEmpty());
        assertNotNull(body.timestamp());
    }

    @Test
    void formatsMissingQueryParameterAsBadRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/attendance");
        MissingServletRequestParameterException exception =
                new MissingServletRequestParameterException("companyId", "UUID");

        ResponseEntity<ApiErrorResponse> response = handler.handleMissingParam(exception, request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        ApiErrorResponse body = response.getBody();
        assertNotNull(body);
        assertEquals(400, body.status());
        assertEquals("Bad Request", body.error());
        assertEquals("Missing required query parameter: companyId", body.message());
        assertEquals("/api/v1/attendance", body.path());
    }
}
