package com.marketplace.config;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.Map;
import java.util.logging.Logger;

/**
 * GlobalExceptionHandler - Catches all unhandled exceptions across every controller.
 *
 * Without this, Spring would return a raw HTML 500 error page when an
 * unexpected exception occurs (e.g. Excel file locked, disk full, null pointer).
 * This handler ensures every error response is clean JSON, matching the
 * { "success": false, "message": "..." } format used throughout the app.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger = Logger.getLogger(GlobalExceptionHandler.class.getName());

    /**
     * Handles any unexpected runtime exception not caught elsewhere.
     * Returns HTTP 500 with a safe, generic message (no stack trace exposed).
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGenericException(Exception ex) {
        logger.severe("Unhandled exception: " + ex.getClass().getSimpleName() + " — " + ex.getMessage());
        return ResponseEntity.status(500).body(Map.of(
            "success", false,
            "message", "An unexpected server error occurred. Please try again or contact support."
        ));
    }

    /**
     * Handles wrong URL parameter types (e.g. /api/products/not-a-number).
     * Returns HTTP 400 instead of 500.
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, Object>> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        logger.warning("Type mismatch: " + ex.getMessage());
        return ResponseEntity.status(400).body(Map.of(
            "success", false,
            "message", "Invalid request parameter: " + ex.getName()
        ));
    }

    /**
     * Handles requests for routes that don't exist.
     * Returns clean JSON 404 instead of Spring's default HTML error page.
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNoResourceFound(NoResourceFoundException ex) {
        return ResponseEntity.status(404).body(Map.of(
            "success", false,
            "message", "Endpoint not found: " + ex.getResourcePath()
        ));
    }

    /**
     * Handles malformed JSON in request bodies.
     */
    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleMalformedJson(Exception ex) {
        logger.warning("Malformed request body: " + ex.getMessage());
        return ResponseEntity.status(400).body(Map.of(
            "success", false,
            "message", "Invalid request body. Please check your JSON format."
        ));
    }
}

