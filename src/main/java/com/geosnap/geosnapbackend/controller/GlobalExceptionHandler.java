package com.geosnap.geosnapbackend.controller;

import com.geosnap.geosnapbackend.dto.ApiErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * [MANEJO GLOBAL DE ERRORES] Intercepta las excepciones lanzadas por cualquier Controller o Service.
 *
 * Gracias a @RestControllerAdvice, no hace falta repetir bloques try/catch en cada controlador:
 * cuando un Service lanza ResponseStatusException (401, 403, 404, 409) o cuando falla @Valid (400),
 * Spring redirige aquí el error y devuelve un JSON uniforme con el formato ApiErrorResponse.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    // Captura los errores de negocio lanzados manualmente con ResponseStatusException (400, 401, 403, 404, 409...).
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiErrorResponse> handleResponseStatus(
            ResponseStatusException exception,
            HttpServletRequest request) {
        HttpStatusCode statusCode = exception.getStatusCode();
        String message = exception.getReason() != null ? exception.getReason() : resolveReasonPhrase(statusCode);
        return buildResponse(statusCode, message, request, Map.of());
    }

    // Captura fallos de validación @Valid en los DTOs de entrada (LoginRequest, AttendanceRequest) -> HTTP 400.
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(
            MethodArgumentNotValidException exception,
            HttpServletRequest request) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (FieldError fieldError : exception.getBindingResult().getFieldErrors()) {
            fieldErrors.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage());
        }
        return buildResponse(HttpStatus.BAD_REQUEST, "Validation failed.", request, fieldErrors);
    }

    // Captura cuando falta un parámetro obligatorio en la URL (ej. GET /api/v1/attendance sin companyId) -> HTTP 400.
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiErrorResponse> handleMissingParam(
            MissingServletRequestParameterException exception,
            HttpServletRequest request) {
        String message = "Missing required query parameter: " + exception.getParameterName();
        return buildResponse(HttpStatus.BAD_REQUEST, message, request, Map.of());
    }

    // Captura cuando un parámetro de la URL tiene formato incorrecto (ej. companyId no es un UUID válido) -> HTTP 400.
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleTypeMismatch(
            MethodArgumentTypeMismatchException exception,
            HttpServletRequest request) {
        String message = "Invalid value for parameter: " + exception.getName();
        return buildResponse(HttpStatus.BAD_REQUEST, message, request, Map.of());
    }

    // Captura JSON mal formado o valores inválidos para enums/fechas (ej. type = "INVALIDO") -> HTTP 400.
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleUnreadableBody(
            HttpMessageNotReadableException exception,
            HttpServletRequest request) {
        return buildResponse(HttpStatus.BAD_REQUEST, "Malformed JSON request body.", request, Map.of());
    }

    private ResponseEntity<ApiErrorResponse> buildResponse(
            HttpStatusCode statusCode,
            String message,
            HttpServletRequest request,
            Map<String, String> fieldErrors) {
        ApiErrorResponse body = new ApiErrorResponse(
                Instant.now(),
                statusCode.value(),
                resolveReasonPhrase(statusCode),
                message,
                request.getRequestURI(),
                fieldErrors
        );
        return ResponseEntity.status(statusCode).body(body);
    }

    private String resolveReasonPhrase(HttpStatusCode statusCode) {
        HttpStatus resolved = HttpStatus.resolve(statusCode.value());
        return resolved != null ? resolved.getReasonPhrase() : statusCode.toString();
    }
}
