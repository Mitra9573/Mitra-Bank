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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.server.ResponseStatusException;
import jakarta.servlet.http.HttpServletRequest;

@RestControllerAdvice
public class GlobalExceptionHandler {

        private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

        @ExceptionHandler(ResourceNotFoundException.class)
        public ResponseEntity<ErrorResponse> handleNotFound(
                        ResourceNotFoundException ex, HttpServletRequest request) {
                return buildResponse(HttpStatus.NOT_FOUND, ex.getMessage(), request, Map.of());
        }

        @ExceptionHandler(BusinessException.class)
        public ResponseEntity<ErrorResponse> handleBusiness(
                        BusinessException ex, HttpServletRequest request) {
                log.debug("Business exception: status={}, path={}",
                                ex.getStatus(), request.getRequestURI());
                ErrorResponse response = new ErrorResponse(
                                Instant.now(), ex.getStatus().value(),
                                ex.getStatus().getReasonPhrase(), ex.getMessage(),
                                request.getRequestURI(), ex.getFieldErrors(),
                                ex.getCode(), ex.getDetails());
                return ResponseEntity.status(ex.getStatus()).body(response);
        }

        // These two handlers cover security exceptions that reach MVC.
        // Security-filter rejections must be diagnosed/configured in SecurityConfig.
        @ExceptionHandler(AccessDeniedException.class)
        public ResponseEntity<ErrorResponse> handleAccessDenied(
                        AccessDeniedException ex, HttpServletRequest request) {
                log.debug("MVC access denied: {}", request.getRequestURI());
                return buildResponse(HttpStatus.FORBIDDEN, "Access denied", request, Map.of());
        }

        @ExceptionHandler(AuthenticationException.class)
        public ResponseEntity<ErrorResponse> handleAuthentication(
                        AuthenticationException ex, HttpServletRequest request) {
                return buildResponse(HttpStatus.UNAUTHORIZED,
                                "Authentication required", request, Map.of());
        }

        @ExceptionHandler(MethodArgumentNotValidException.class)
        public ResponseEntity<ErrorResponse> handleValidation(
                        MethodArgumentNotValidException ex, HttpServletRequest request) {
                Map<String, String> errors = new HashMap<>();
                ex.getBindingResult().getFieldErrors()
                                .forEach(error -> errors.merge(error.getField(), error.getDefaultMessage() == null
                                                ? "Invalid value"
                                                : error.getDefaultMessage(),
                                                (first, next) -> first.equals(next) ? first : first + "; " + next));
                return buildResponse(HttpStatus.BAD_REQUEST,
                                "Request validation failed", request, errors);
        }

        @ExceptionHandler(HttpMessageNotReadableException.class)
        public ResponseEntity<ErrorResponse> handleInvalidJson(
                        HttpMessageNotReadableException ex, HttpServletRequest request) {
                return buildResponse(HttpStatus.BAD_REQUEST,
                                "Invalid or malformed request body", request, Map.of());
        }

        @ExceptionHandler(DataIntegrityViolationException.class)
        public ResponseEntity<ErrorResponse> handleDatabaseError(
                        DataIntegrityViolationException ex, HttpServletRequest request) {
                // Map the named unique indexes from the migration without exposing SQL or input
                // data.
                for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
                        if (cause instanceof org.hibernate.exception.ConstraintViolationException violation) {
                                String constraint = violation.getConstraintName();
                                if ("uq_customers_phone".equalsIgnoreCase(constraint)) {
                                        return buildResponse(HttpStatus.CONFLICT, "Phone number already registered",
                                                        request, Map.of("phone", "Phone number already registered"));
                                }
                                if ("uq_customers_email_ci".equalsIgnoreCase(constraint)) {
                                        return buildResponse(HttpStatus.CONFLICT, "Email already registered",
                                                        request, Map.of("email", "Email already registered"));
                                }
                        }
                        if (cause == cause.getCause())
                                break;
                }
                // Log only safe diagnostic metadata, not failed SQL values.
                log.warn("Database constraint violation at {}", request.getRequestURI());
                return buildResponse(HttpStatus.CONFLICT,
                                "Request conflicts with database constraints", request, Map.of());
        }

        @ExceptionHandler(OptimisticLockingFailureException.class)
        public ResponseEntity<ErrorResponse> handleConcurrency(
                        OptimisticLockingFailureException ex, HttpServletRequest request) {
                return buildResponse(HttpStatus.CONFLICT,
                                "Resource was modified by another request", request, Map.of());
        }

        @ExceptionHandler(ResponseStatusException.class)
        public ResponseEntity<ErrorResponse> handleStatusException(
                        ResponseStatusException ex, HttpServletRequest request) {
                HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
                if (status == null) {
                        status = HttpStatus.INTERNAL_SERVER_ERROR;
                }
                return buildResponse(status,
                                status.is5xxServerError()
                                                ? "An unexpected server error occurred"
                                                : ex.getReason(),
                                request, Map.of());
        }

        @ExceptionHandler(MissingRequestHeaderException.class)
        public ResponseEntity<ErrorResponse> handleMissingHeader(
                        MissingRequestHeaderException ex, HttpServletRequest request) {
                return buildResponse(HttpStatus.BAD_REQUEST,
                                "Required header is missing: " + ex.getHeaderName(), request, Map.of());
        }

        @ExceptionHandler(PessimisticLockingFailureException.class)
        public ResponseEntity<ErrorResponse> handleLockFailure(
                        PessimisticLockingFailureException ex, HttpServletRequest request) {
                log.warn("Database lock failure at {}", request.getRequestURI());
                return buildResponse(HttpStatus.SERVICE_UNAVAILABLE,
                                "Transaction temporarily unavailable. Please retry using the same idempotency key.",
                                request, Map.of());
        }

        @ExceptionHandler(QueryTimeoutException.class)
        public ResponseEntity<ErrorResponse> handleQueryTimeout(
                        QueryTimeoutException ex, HttpServletRequest request) {
                log.warn("Database query timeout at {}", request.getRequestURI());
                return buildResponse(HttpStatus.SERVICE_UNAVAILABLE,
                                "Request timed out. Please retry using the same idempotency key.",
                                request, Map.of());
        }

        // Uploads larger than spring.servlet.multipart.max-file-size
        @ExceptionHandler(MaxUploadSizeExceededException.class)
        public ResponseEntity<ErrorResponse> handleUploadTooLarge(
                        MaxUploadSizeExceededException ex, HttpServletRequest request) {
                return buildResponse(HttpStatus.PAYLOAD_TOO_LARGE,
                                "Photo must be 2 MB or smaller", request, Map.of());
        }

        // ==========================================
        // CATCH-ALL: must stay LAST and be the only
        // handler for plain Exception
        // ==========================================
        @ExceptionHandler(Exception.class)
        public ResponseEntity<ErrorResponse> handleUnexpected(
                        Exception ex, HttpServletRequest request) {

                // Spring MVC's own exceptions (wrong method, unsupported media type,
                // missing parameter, unknown path...) already know their HTTP status.
                // Keep it instead of reporting everything as 500.
                // Fully qualified because it shares a name with our ErrorResponse record.
                if (ex instanceof org.springframework.web.ErrorResponse frameworkError) {

                        HttpStatus status = HttpStatus.resolve(frameworkError.getStatusCode().value());

                        if (status != null && status.is4xxClientError()) {
                                log.debug("Client error {} at {}",
                                                status.value(), request.getRequestURI());
                                return buildResponse(status, status.getReasonPhrase(),
                                                request, Map.of());
                        }
                }

                // Anything else is a real server bug. The FULL stack trace goes to
                // the log. The client only gets a safe, generic message.
                log.error("Unexpected error on {} {}",
                                request.getMethod(), request.getRequestURI(), ex);

                return buildResponse(HttpStatus.INTERNAL_SERVER_ERROR,
                                "Something went wrong while processing your request.",
                                request, Map.of());
        }

        private ResponseEntity<ErrorResponse> buildResponse(
                        HttpStatus status, String message, HttpServletRequest request,
                        Map<String, String> fieldErrors) {
                ErrorResponse response = new ErrorResponse(
                                Instant.now(), status.value(), status.getReasonPhrase(),
                                message, request.getRequestURI(), fieldErrors);

                return ResponseEntity.status(status).body(response);
        }
}
