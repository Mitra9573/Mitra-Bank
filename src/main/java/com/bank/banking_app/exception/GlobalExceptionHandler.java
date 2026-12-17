package com.bank.banking_app.exception;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import jakarta.servlet.http.HttpServletRequest;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log =
        LoggerFactory.getLogger(
            GlobalExceptionHandler.class
        );

    // 1. Resource Not Found - 404
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(
            ResourceNotFoundException ex,
            HttpServletRequest request) {

        return buildResponse(
            HttpStatus.NOT_FOUND,
            ex.getMessage(),
            request,
            Map.of()
        );
    }

    // 2. Business Exception
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusiness(
            BusinessException ex,
            HttpServletRequest request) {

        return buildResponse(
            ex.getStatus(),
            ex.getMessage(),
            request,
            Map.of()
        );
    }

    // 3. Request Validation - 400
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(
            MethodArgumentNotValidException ex,
            HttpServletRequest request) {

        Map<String, String> errors = new HashMap<>();

        ex.getBindingResult()
            .getFieldErrors()
            .forEach(error ->
                errors.put(
                    error.getField(),
                    error.getDefaultMessage()
                )
            );

        return buildResponse(
            HttpStatus.BAD_REQUEST,
            "Request validation failed",
            request,
            errors
        );
    }

    // 4. Invalid JSON - 400
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleInvalidJson(
            HttpMessageNotReadableException ex,
            HttpServletRequest request) {

        return buildResponse(
            HttpStatus.BAD_REQUEST,
            "Invalid or malformed request body",
            request,
            Map.of()
        );
    }

    // 5. Database Constraint Violation - 409
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDatabaseError(
            DataIntegrityViolationException ex,
            HttpServletRequest request) {

        log.warn(
            "Database constraint violation at {}",
            request.getRequestURI()
        );

        return buildResponse(
            HttpStatus.CONFLICT,
            "Request conflicts with database constraints",
            request,
            Map.of()
        );
    }

    // 6. Concurrent Modification - 409
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ErrorResponse> handleConcurrency(
            OptimisticLockingFailureException ex,
            HttpServletRequest request) {

        return buildResponse(
            HttpStatus.CONFLICT,
            "Resource was modified by another request",
            request,
            Map.of()
        );
    }

    // 7. Existing ResponseStatusException
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponse> handleStatusException(
            ResponseStatusException ex,
            HttpServletRequest request) {

        HttpStatus status =
            HttpStatus.resolve(ex.getStatusCode().value());

        if (status == null) {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
        }

        return buildResponse(
            status,
            status.is5xxServerError()
                ? "An unexpected server error occurred"
                : ex.getReason(),
            request,
            Map.of()
        );
    }

    // 8. Missing Request Header - 400
    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ErrorResponse> handleMissingHeader(
            MissingRequestHeaderException ex,
            HttpServletRequest request) {

        return buildResponse(
            HttpStatus.BAD_REQUEST,
            "Required header is missing: "
                + ex.getHeaderName(),
            request,
            Map.of()
        );
    }

    // 9. NEW: Pessimistic Lock Failure - 503
    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ResponseEntity<ErrorResponse> handleLockFailure(
            PessimisticLockingFailureException ex,
            HttpServletRequest request) {

        log.warn(
            "Database lock failure at {}",
            request.getRequestURI(),
            ex
        );

        return buildResponse(
            HttpStatus.SERVICE_UNAVAILABLE,
            "Transaction temporarily unavailable. "
                + "Please retry using the same idempotency key.",
            request,
            Map.of()
        );
    }

    // 10. NEW: Database Query Timeout - 503
    @ExceptionHandler(QueryTimeoutException.class)
    public ResponseEntity<ErrorResponse> handleQueryTimeout(
            QueryTimeoutException ex,
            HttpServletRequest request) {

        log.warn(
            "Database query timeout at {}",
            request.getRequestURI(),
            ex
        );

        return buildResponse(
            HttpStatus.SERVICE_UNAVAILABLE,
            "Request timed out. "
                + "Please retry using the same idempotency key.",
            request,
            Map.of()
        );
    }

    // Common response builder
    private ResponseEntity<ErrorResponse> buildResponse(
            HttpStatus status,
            String message,
            HttpServletRequest request,
            Map<String, String> fieldErrors) {

        ErrorResponse response = new ErrorResponse(
            Instant.now(),
            status.value(),
            status.getReasonPhrase(),
            message,
            request.getRequestURI(),
            fieldErrors
        );

        return ResponseEntity
            .status(status)
            .body(response);
    }
}