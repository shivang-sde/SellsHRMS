package com.sellspark.SellsHRMS.controller.api.connect;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.sellspark.SellsHRMS.dto.connect.ConnectHandoffError;
import com.sellspark.SellsHRMS.dto.connect.ConnectHandoffErrorCodes;
import com.sellspark.SellsHRMS.service.connect.HandoffCorrelationId;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Scoped error handler for {@code POST /api/hrms/connect-handoff}.
 *
 * <p>Applies only to {@link ConnectHandoffController}, so the global seven-field
 * {@code ErrorResponse} envelope of every other HRMS route is untouched (PO-04, C-05). Handles the
 * failures that occur before or around the controller method — authorities, body binding and
 * unexpected runtime faults — and always answers with the two-field envelope plus the correlation
 * header.
 *
 * <p>{@code PO-13} (the 401 entry point for unauthenticated calls) is **not** implemented here: it
 * remains a pending decision, and this advice never runs for an unauthenticated request because the
 * servlet filter answers first.
 */
@RestControllerAdvice(assignableTypes = ConnectHandoffController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ConnectHandoffErrorAdvice {

    private static final Logger log = LoggerFactory.getLogger(ConnectHandoffErrorAdvice.class);

    /** Authenticated but lacking {@code ORG_ADMIN}/{@code SUPER_ADMIN}. */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ConnectHandoffError> handleAccessDenied(HttpServletRequest request) {
        String correlation = correlationOf(request);
        log.warn("connect-handoff rejected: insufficient authorities correlationId={}", correlation);
        return error(HttpStatus.FORBIDDEN,
                ConnectHandoffErrorCodes.INSUFFICIENT_AUTHORITIES,
                "You do not have permission to start Connect.",
                correlation);
    }

    /** Bean-validation failure: missing, blank, malformed or out-of-shape identifiers. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ConnectHandoffError> handleInvalidBody(MethodArgumentNotValidException ex,
            HttpServletRequest request) {
        String correlation = correlationOf(request);
        log.info("connect-handoff rejected: invalid request body correlationId={}", correlation);
        return error(HttpStatus.BAD_REQUEST,
                ConnectHandoffErrorCodes.INVALID_REQUEST,
                firstFieldMessage(ex),
                correlation);
    }

    /** Unreadable JSON, or a JSON value that cannot be bound to the declared field type. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ConnectHandoffError> handleUnreadableBody(HttpServletRequest request) {
        String correlation = correlationOf(request);
        log.info("connect-handoff rejected: unreadable request body correlationId={}", correlation);
        return error(HttpStatus.BAD_REQUEST,
                ConnectHandoffErrorCodes.INVALID_REQUEST,
                "The request body is malformed or contains an invalid value.",
                correlation);
    }

    /** Wrong {@code Content-Type}; the contract's request is JSON only (EI-05: "wrong type" → 400). */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ConnectHandoffError> handleUnsupportedMediaType(HttpServletRequest request) {
        String correlation = correlationOf(request);
        log.info("connect-handoff rejected: unsupported media type correlationId={}", correlation);
        return error(HttpStatus.BAD_REQUEST,
                ConnectHandoffErrorCodes.INVALID_REQUEST,
                "The request body must be application/json.",
                correlation);
    }

    /**
     * Unavoidable catch-all for this endpoint only. Servlet-level exceptions (405, 415) are handled
     * elsewhere; this covers runtime faults and never leaks a stack trace, SQL text or claim value.
     */
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ConnectHandoffError> handleUnexpected(RuntimeException ex,
            HttpServletRequest request) {
        String correlation = correlationOf(request);
        log.error("connect-handoff failed: unexpected error correlationId={}", correlation);
        return error(HttpStatus.INTERNAL_SERVER_ERROR,
                ConnectHandoffErrorCodes.INTERNAL_ERROR,
                "An unexpected error occurred. Correlation id: " + correlation,
                correlation);
    }

    private static ResponseEntity<ConnectHandoffError> error(HttpStatus status, String code,
            String message, String correlation) {
        return ResponseEntity.status(status)
                .header(HandoffCorrelationId.HEADER, correlation)
                .body(new ConnectHandoffError(code, message));
    }

    private static String correlationOf(HttpServletRequest request) {
        return HandoffCorrelationId.normalise(
                request.getHeader(HandoffCorrelationId.HEADER));
    }

    /**
     * The first field error message, which is always one of this DTO's own constant messages.
     *
     * @param ex validation failure
     * @return a safe, bounded message
     */
    private static String firstFieldMessage(MethodArgumentNotValidException ex) {
        FieldError fieldError = ex.getBindingResult().getFieldError();
        if (fieldError == null || fieldError.getDefaultMessage() == null
                || fieldError.getDefaultMessage().isBlank()) {
            return "The request body is not valid.";
        }
        return fieldError.getDefaultMessage();
    }
}
