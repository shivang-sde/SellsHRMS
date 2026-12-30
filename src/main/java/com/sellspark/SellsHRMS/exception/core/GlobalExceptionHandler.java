package com.sellspark.SellsHRMS.exception.core;

import com.sellspark.SellsHRMS.dto.error.ErrorResponse;
import com.sellspark.SellsHRMS.exception.PasswordValidationException;
import com.sellspark.SellsHRMS.notification.exception.InvalidSMTPConfigException;
import com.sellspark.SellsHRMS.notification.exception.NotificationDisabledException;

import lombok.extern.slf4j.Slf4j;

import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.InvalidDataAccessResourceUsageException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.jpa.JpaSystemException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.security.access.AccessDeniedException;

import java.sql.SQLSyntaxErrorException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Global exception handler for all REST controllers
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

        /**
         * A path that has no handler is a 404, not an internal server error.
         * Before this handler, an unmapped page such as /home fell into the
         * generic Exception handler and returned HTTP 500 with a trace id.
         */
        @ExceptionHandler({ NoResourceFoundException.class, NoHandlerFoundException.class })
        public ResponseEntity<ErrorResponse> handleNotFound(Exception ex, WebRequest request) {
                String traceId = java.util.UUID.randomUUID().toString();
                log.warn("TraceID={} | No handler for path: {}", traceId, getPath(request));
                ErrorResponse errorResponse = ErrorResponse.of(
                                HttpStatus.NOT_FOUND.value(),
                                "Not Found",
                                "NOT_FOUND",
                                "The requested page was not found.",
                                getPath(request));
                errorResponse.setTraceId(traceId);
                return new ResponseEntity<>(errorResponse, HttpStatus.NOT_FOUND);
        }

        /**
         * Handle all other exceptions
         */

        @ExceptionHandler(Exception.class)
        public ResponseEntity<ErrorResponse> handleAllExceptions(Exception ex, WebRequest request) {
                String traceId = java.util.UUID.randomUUID().toString();
                MDC.put("traceId", traceId);

                Throwable root = unwrapCause(ex);

                // If the underlying cause is an HRMSException, handle it properly
                if (root instanceof HRMSException hrmsEx) {
                        log.error("TraceID={} | HRMS Exception unwrapped: {}", traceId, hrmsEx.getMessage(), hrmsEx);

                        ErrorResponse errorResponse = ErrorResponse.of(
                                        hrmsEx.getHttpStatus().value(),
                                        hrmsEx.getHttpStatus().getReasonPhrase(),
                                        hrmsEx.getErrorCode(),
                                        hrmsEx.getMessage(),
                                        getPath(request));
                        errorResponse.setTraceId(traceId);
                        return new ResponseEntity<>(errorResponse, hrmsEx.getHttpStatus());
                }

                // Fallback generic handler for other exceptions
                log.error("TraceID={} | Unexpected error: {}", traceId, ex.getMessage(), ex);
                ErrorResponse errorResponse = ErrorResponse.of(
                                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                                "Internal Server Error",
                                "INTERNAL_ERROR",
                                "Something went wrong. Please contact support.",
                                getPath(request));
                errorResponse.setTraceId(traceId);

                return new ResponseEntity<>(errorResponse, HttpStatus.INTERNAL_SERVER_ERROR);
        }

        @ExceptionHandler(InvalidSMTPConfigException.class)
        public ResponseEntity<Map<String, String>> handleInvalidSmtp(
                        InvalidSMTPConfigException ex) {

                log.warn("Invalid SMTP configuration: {}", ex.getMessage());
                String message = ex.getMessage();
                if (message == null || message.isBlank()) {
                        message = "Unable to connect to email server. Please verify your SMTP settings.";
                }
                return ResponseEntity.badRequest()
                                .body(Map.of("error", "Configuration Error",
                                                "message", message));
        }

        @ExceptionHandler(NotificationDisabledException.class)
        public ResponseEntity<Map<String, String>> handleNotificationDisabled(
                        NotificationDisabledException ex) {

                log.debug("Notification disabled: {}", ex.getMessage());
                return ResponseEntity.ok()
                                .body(Map.of("status", "skipped",
                                                "message", "Notification is disabled for this configuration"));
        }

        /**
         * Helper: unwrap nested causes (TransactionSystemException,
         * InvocationTargetException, etc.)
         */
        private Throwable unwrapCause(Throwable ex) {
                Throwable result = ex;
                while (result.getCause() != null && result != result.getCause()) {
                        result = result.getCause();
                        if (result instanceof HRMSException) {
                                return result; // Stop when we find our business exception
                        }
                }
                return ex;
        }

        /**
         * Handle custom HRMS exceptions
         */
        @ExceptionHandler(HRMSException.class)
        public ResponseEntity<ErrorResponse> handleHRMSException(
                        HRMSException ex,
                        WebRequest request) {

                log.error("HRMS Business Exception: [{}]: {} ", ex.getErrorCode(), ex.getMessage());

                ErrorResponse errorResponse = ErrorResponse.of(
                                ex.getHttpStatus().value(),
                                ex.getHttpStatus().getReasonPhrase(),
                                ex.getErrorCode(),
                                ex.getMessage(),
                                getPath(request));

                return new ResponseEntity<>(errorResponse, ex.getHttpStatus());
        }

        /**
         * Handle validation errors (@Valid annotation)
         */
        @ExceptionHandler(MethodArgumentNotValidException.class)
        public ResponseEntity<ErrorResponse> handleValidationException(
                        MethodArgumentNotValidException ex,
                        WebRequest request) {

                log.error("Validation failed", ex);

                List<ErrorResponse.ValidationError> validationErrors = new ArrayList<>();

                ex.getBindingResult().getAllErrors().forEach(error -> {
                        String fieldName = ((FieldError) error).getField();
                        String errorMessage = error.getDefaultMessage();
                        Object rejectedValue = ((FieldError) error).getRejectedValue();

                        validationErrors.add(ErrorResponse.ValidationError.builder()
                                        .field(fieldName)
                                        .message(errorMessage)
                                        .rejectedValue(rejectedValue)
                                        .build());
                });

                ErrorResponse errorResponse = ErrorResponse.withValidationErrors(
                                HttpStatus.BAD_REQUEST.value(),
                                "Validation failed for one or more fields",
                                getPath(request),
                                validationErrors);

                return new ResponseEntity<>(errorResponse, HttpStatus.BAD_REQUEST);
        }

        
@ExceptionHandler(DataIntegrityViolationException.class)
public ResponseEntity<ErrorResponse> handleDataIntegrityViolation(
        DataIntegrityViolationException ex,
        WebRequest request) {

    String traceId = java.util.UUID.randomUUID().toString();
    MDC.put("traceId", traceId);

    try {
        HRMSException translated = DbExceptionTranslator.translate(ex);

        if (translated == null) {
            translated = new HRMSException(
                    "This record conflicts with existing data. Please review your entries and try again.",
                    "DB_CONSTRAINT_VIOLATION",
                    HttpStatus.CONFLICT);
        }

        log.error(
                "TraceID={} | Database integrity violation | ErrorCode={}",
                traceId,
                translated.getErrorCode(),
                ex);

        ErrorResponse errorResponse = ErrorResponse.of(
                translated.getHttpStatus().value(),
                translated.getHttpStatus().getReasonPhrase(),
                translated.getErrorCode(),
                translated.getMessage(),
                getPath(request));

        errorResponse.setTraceId(traceId);

        return new ResponseEntity<>(
                errorResponse,
                translated.getHttpStatus());

    } finally {
        MDC.remove("traceId");
    }
}


        @ExceptionHandler({ InvalidDataAccessResourceUsageException.class,
                        SQLSyntaxErrorException.class,
                        JpaSystemException.class
        })
        public ResponseEntity<ErrorResponse> handleInvalidSql(Exception ex,
                        WebRequest request) {

                String traceId = java.util.UUID.randomUUID().toString();
                MDC.put("traceId", traceId);

                HRMSException translated = DbExceptionTranslator.translate(ex);

                if (translated == null) {
                        translated = new HRMSException(
                                        "Internal database query syntax error. Please contact support.",
                                        "SQL_SYNTAX_ERROR",
                                        HttpStatus.INTERNAL_SERVER_ERROR);
                }
                log.error("TraceID={} | Database query syntax error: {}", traceId, translated.getMessage(), ex);

                ErrorResponse errorResponse = ErrorResponse.of(
                                translated.getHttpStatus().value(),
                                translated.getHttpStatus().getReasonPhrase(),
                                translated.getErrorCode(),
                                translated.getMessage(),
                                getPath(request));
                errorResponse.setTraceId(traceId);

                MDC.remove("traceId");
                return new ResponseEntity<>(errorResponse, translated.getHttpStatus());
        }

        @ExceptionHandler(AccessDeniedException.class)
        public ResponseEntity<ErrorResponse> handleAccessDenied(
                        AccessDeniedException ex,
                        WebRequest request) {

                log.warn("Access denied: {}", ex.getMessage());

                ErrorResponse errorResponse = ErrorResponse.of(
                                HttpStatus.FORBIDDEN.value(),
                                "Forbidden",
                                "ACCESS_DENIED",
                                "You do not have permission to perform this action.",
                                getPath(request));

                return new ResponseEntity<>(errorResponse, HttpStatus.FORBIDDEN);
        }

        /**
         * Handle missing request parameters
         */
        @ExceptionHandler(MissingServletRequestParameterException.class)
        public ResponseEntity<ErrorResponse> handleMissingParams(
                        MissingServletRequestParameterException ex,
                        WebRequest request) {

                log.error("Missing parameter: {}", ex.getParameterName(), ex);

                ErrorResponse errorResponse = ErrorResponse.of(
                                HttpStatus.BAD_REQUEST.value(),
                                "Bad Request",
                                "MISSING_PARAMETER",
                                String.format("Required parameter '%s' is missing", ex.getParameterName()),
                                getPath(request));

                return new ResponseEntity<>(errorResponse, HttpStatus.BAD_REQUEST);
        }

        /**
         * Handle type mismatch (e.g., string instead of number)
         */
        @ExceptionHandler(MethodArgumentTypeMismatchException.class)
        public ResponseEntity<ErrorResponse> handleTypeMismatch(
                        MethodArgumentTypeMismatchException ex,
                        WebRequest request) {

                log.error("Type mismatch for parameter: {}", ex.getName(), ex);

                String message = String.format(
                                "Parameter '%s' should be of type %s but received '%s'",
                                ex.getName(),
                                ex.getRequiredType() != null ? ex.getRequiredType().getSimpleName() : "unknown",
                                ex.getValue());

                ErrorResponse errorResponse = ErrorResponse.of(
                                HttpStatus.BAD_REQUEST.value(),
                                "Bad Request",
                                "TYPE_MISMATCH",
                                message,
                                getPath(request));

                return new ResponseEntity<>(errorResponse, HttpStatus.BAD_REQUEST);
        }

        /**
         * Handle malformed JSON
         */
        @ExceptionHandler(HttpMessageNotReadableException.class)
        public ResponseEntity<ErrorResponse> handleHttpMessageNotReadable(
                        HttpMessageNotReadableException ex,
                        WebRequest request) {

                log.error("Malformed JSON request", ex);

                ErrorResponse errorResponse = ErrorResponse.of(
                                HttpStatus.BAD_REQUEST.value(),
                                "Bad Request",
                                "MALFORMED_JSON",
                                "Malformed JSON request. Please check your request body",
                                getPath(request));

                return new ResponseEntity<>(errorResponse, HttpStatus.BAD_REQUEST);
        }

        /**
         * Handle file upload size exceeded
         */
        @ExceptionHandler(MaxUploadSizeExceededException.class)
        public ResponseEntity<ErrorResponse> handleMaxUploadSizeExceeded(
                        MaxUploadSizeExceededException ex,
                        WebRequest request) {

                log.error("File size exceeded", ex);

                ErrorResponse errorResponse = ErrorResponse.of(
                                HttpStatus.PAYLOAD_TOO_LARGE.value(),
                                "Payload Too Large",
                                "FILE_SIZE_EXCEEDED",
                                "File size exceeds the maximum allowed limit (5MB)",
                                getPath(request));

                return new ResponseEntity<>(errorResponse, HttpStatus.PAYLOAD_TOO_LARGE);
        }

        /**
         * Handle IllegalArgumentException
         */
        @ExceptionHandler(IllegalArgumentException.class)
        public ResponseEntity<ErrorResponse> handleIllegalArgument(
                        IllegalArgumentException ex,
                        WebRequest request) {

                log.error("Illegal argument", ex);

                ErrorResponse errorResponse = ErrorResponse.of(
                                HttpStatus.BAD_REQUEST.value(),
                                "Bad Request",
                                "ILLEGAL_ARGUMENT",
                                ex.getMessage(),
                                getPath(request));

                return new ResponseEntity<>(errorResponse, HttpStatus.BAD_REQUEST);
        }

        /**
         * Handle NullPointerException
         */
        @ExceptionHandler(NullPointerException.class)
        public ResponseEntity<ErrorResponse> handleNullPointer(
                        NullPointerException ex,
                        WebRequest request) {

                log.error("Null pointer exception", ex);

                ErrorResponse errorResponse = ErrorResponse.of(
                                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                                "Internal Server Error",
                                "NULL_POINTER",
                                "A null value was encountered where it was not expected. Please contact support.",
                                getPath(request));

                return new ResponseEntity<>(errorResponse, HttpStatus.INTERNAL_SERVER_ERROR);
        }

        @ExceptionHandler(PasswordValidationException.class)
        public ResponseEntity<ErrorResponse> handlePasswordValidationException(
                        PasswordValidationException ex,
                        WebRequest request) {

                log.error("Password validation error: {}", ex.getMessage(), ex);

                ErrorResponse errorResponse = ErrorResponse.of(
                                ex.getStatus().value(),
                                ex.getStatus().getReasonPhrase(),
                                "PASSWORD_VALIDATION_FAILED",
                                ex.getMessage(),
                                getPath(request));

                return new ResponseEntity<>(errorResponse, ex.getStatus());
        }

        /**
         * Extract request path from WebRequest
         */
        private String getPath(WebRequest request) {
                return request.getDescription(false).replace("uri=", "");
        }
}