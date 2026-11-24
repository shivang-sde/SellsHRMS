
package com.sellspark.SellsHRMS.exception.core;

import java.sql.SQLException;
import java.util.Optional;

import org.hibernate.exception.ConstraintViolationException;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.InvalidDataAccessResourceUsageException;
import org.springframework.http.HttpStatus;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public final class DbExceptionTranslator {

    private DbExceptionTranslator() {
    }

    /**
     * Try to translate a throwable into HRMSException.
     * Return null if the exception cannot be translated.
     */
    public static HRMSException translate(Throwable t) {

        if (t == null) {
            return null;
        }

        String traceId = MDC.get("traceId");

        // Avoid double-wrapping an existing HRMSException.
        if (t instanceof HRMSException hrms) {
            return hrms;
        }

        // Spring Data integrity exception.
        if (t instanceof DataIntegrityViolationException dive) {
            log.debug(
                    "[TRACE:{}] Received DataIntegrityViolationException: {}",
                    traceId,
                    dive.getMessage());

            return translateFromThrowable(dive);
        }

        // Invalid SQL or JPA query.
        if (t instanceof InvalidDataAccessResourceUsageException usageEx) {

            log.error(
                    "[TRACE:{}] Invalid SQL or JPA query: {}",
                    traceId,
                    usageEx.getMessage(),
                    usageEx);

            Throwable cause = usageEx;

            while (cause != null) {

                if (cause instanceof SQLException sqlEx) {
                    return translateFromSqlException(sqlEx);
                }

                cause = cause.getCause();
            }

            return new HRMSException(
                    "Internal database query syntax error. Please contact the administrator.",
                    "SQL_SYNTAX_ERROR",
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }

        // Hibernate constraint violation.
        if (t instanceof ConstraintViolationException hibernateCve) {

            log.debug(
                    "[TRACE:{}] Received Hibernate ConstraintViolationException: {}",
                    traceId,
                    hibernateCve.getMessage());

            return translateFromHibernate(hibernateCve);
        }

        // Search nested exception causes.
        Throwable current = t;

        while (current != null) {

            if (current instanceof ConstraintViolationException hibernateChainCve) {
                return translateFromHibernate(hibernateChainCve);
            }

            if (current instanceof DataIntegrityViolationException diveChain) {
                return translateFromThrowable(diveChain);
            }

            if (current instanceof SQLException sqlEx) {
                return translateFromSqlException(sqlEx);
            }

            current = current.getCause();
        }

        log.debug(
                "[TRACE:{}] Unable to translate exception type: {}",
                traceId,
                t.getClass().getName());

        return null;
    }

    /**
     * Translate Spring Data integrity exceptions.
     */
    private static HRMSException translateFromThrowable(Throwable t) {

        Throwable root = (t instanceof DataIntegrityViolationException dive)
                ? dive.getMostSpecificCause()
                : t.getCause();

        if (root instanceof ConstraintViolationException hibernateEx) {
            return translateFromHibernate(hibernateEx);
        }

        if (root instanceof SQLException sqlEx) {
            return translateFromSqlException(sqlEx);
        }

        // Fallback: walk the complete cause chain.
        Throwable current = t;

        while (current != null) {

            if (current instanceof ConstraintViolationException hibernateEx) {
                return translateFromHibernate(hibernateEx);
            }

            if (current instanceof SQLException sqlEx) {
                return translateFromSqlException(sqlEx);
            }

            current = current.getCause();
        }

        return null;
    }

    /**
     * Translate Hibernate constraint violations.
     */
    private static HRMSException translateFromHibernate(
            ConstraintViolationException hibernateEx) {

        String traceId = MDC.get("traceId");

        log.error(
                "[TRACE:{}] Hibernate constraint violation: constraintName={}, message={}",
                traceId,
                hibernateEx.getConstraintName(),
                hibernateEx.getMessage(),
                hibernateEx);

        // Extract underlying SQL exception if available.
        SQLException sqlEx = Optional
                .ofNullable(hibernateEx.getSQLException())
                .orElse(null);

        if (sqlEx != null) {
            return translateFromSqlException(sqlEx);
        }

        // Fallback using constraint name.
        String constraint = hibernateEx.getConstraintName();

        if (constraint != null
                && constraint.toLowerCase().contains("fk")) {

            return new HRMSException(
                    "This record cannot be deleted because it is referenced by other data.",
                    "RESOURCE_IN_USE",
                    HttpStatus.CONFLICT);
        }

        return new HRMSException(
                "A database constraint was violated.",
                "DB_CONSTRAINT_VIOLATION",
                HttpStatus.CONFLICT);
    }

    /**
     * Translate SQL exceptions into safe, user-friendly HRMS exceptions.
     */
    private static HRMSException translateFromSqlException(SQLException sqlEx) {

        String sqlState = sqlEx.getSQLState();
        int errorCode = sqlEx.getErrorCode();

        String msg = sqlEx.getMessage() == null
                ? ""
                : sqlEx.getMessage();

        String traceId = MDC.get("traceId");

        log.error(
                "[TRACE:{}] SQLException detected: SQLState={}, ErrorCode={}",
                traceId,
                sqlState,
                errorCode,
                sqlEx);

        // --------------------------------------------------
        // UNIQUE / DUPLICATE CONSTRAINTS
        // Check before generic SQLState 23000.
        // MySQL: 1062
        // PostgreSQL: 23505
        // --------------------------------------------------

        if (errorCode == 1062 || "23505".equals(sqlState)) {

            return new HRMSException(
                    "A record with the same unique value already exists. Please use a different value.",
                    "DUPLICATE_ENTRY",
                    HttpStatus.CONFLICT);
        }

        // --------------------------------------------------
        // FOREIGN KEY / GENERIC INTEGRITY CONSTRAINTS
        // --------------------------------------------------

        if ("23000".equals(sqlState)) {

            return new HRMSException(
                    "This operation conflicts with existing records. Please check the related data.",
                    "INTEGRITY_ERROR",
                    HttpStatus.CONFLICT);
        }

        // --------------------------------------------------
        // MYSQL-SPECIFIC ERROR HANDLING
        // --------------------------------------------------

        switch (errorCode) {

            // FOREIGN KEY CONSTRAINTS
            case 1451:
                return new HRMSException(
                        resolveForeignKeyMessage(msg),
                        "RESOURCE_IN_USE",
                        HttpStatus.CONFLICT);

            case 1452:
                return new HRMSException(
                        "Cannot create or update record because a referenced entity does not exist.",
                        "INVALID_REFERENCE",
                        HttpStatus.BAD_REQUEST);

            // NOT NULL / REQUIRED FIELD
            case 1048:
                return new HRMSException(
                        "Missing required data. A mandatory field was null.",
                        "NULL_CONSTRAINT",
                        HttpStatus.BAD_REQUEST);

            case 1364:
                return new HRMSException(
                        "Missing required field value. No default value is defined.",
                        "MISSING_DEFAULT",
                        HttpStatus.BAD_REQUEST);

            // SQL SYNTAX / SCHEMA
            case 1064:
                return new HRMSException(
                        "Internal database query syntax error. Please contact the administrator.",
                        "SQL_SYNTAX_ERROR",
                        HttpStatus.INTERNAL_SERVER_ERROR);

            case 1146:
                return new HRMSException(
                        "The requested database table does not exist. Contact administrator.",
                        "TABLE_NOT_FOUND",
                        HttpStatus.INTERNAL_SERVER_ERROR);

            case 1054:
                return new HRMSException(
                        "A database column referenced in the query does not exist. Please contact support.",
                        "UNKNOWN_COLUMN",
                        HttpStatus.INTERNAL_SERVER_ERROR);

            // DATA TYPE / VALUE ERRORS
            case 1264:
            case 1265:
                return new HRMSException(
                        "Invalid or out-of-range value provided for one of the fields.",
                        "INVALID_DATA_VALUE",
                        HttpStatus.BAD_REQUEST);

            case 1366:
                return new HRMSException(
                        "Invalid data type provided. Please check your input values.",
                        "DATA_TYPE_MISMATCH",
                        HttpStatus.BAD_REQUEST);

            // LOCKS / DEADLOCKS
            case 1205:
                return new HRMSException(
                        "Database operation timed out due to locking. Please retry.",
                        "LOCK_TIMEOUT",
                        HttpStatus.CONFLICT);

            case 1213:
                return new HRMSException(
                        "Database deadlock occurred. Please retry the operation.",
                        "DEADLOCK",
                        HttpStatus.CONFLICT);

            // CONNECTION / SERVER
            case 2002:
            case 2006:
                return new HRMSException(
                        "Database connection error. Please try again later.",
                        "DB_CONNECTION_ERROR",
                        HttpStatus.SERVICE_UNAVAILABLE);

            // DEFAULT FALLBACK
            default:
                return new HRMSException(
                        "A database error occurred. Please contact support if it persists.",
                        "DB_ERROR",
                        HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Resolve user-friendly foreign key constraint messages.
     */
    private static String resolveForeignKeyMessage(String msg) {

        String lower = msg == null
                ? ""
                : msg.toLowerCase();

        if (lower.contains("tbl_employee")
                && lower.contains("tbl_designation")) {

            return "This designation cannot be deleted because it is assigned to one or more employees.";
        }

        if (lower.contains("tbl_employee")
                && lower.contains("tbl_department")) {

            return "This department cannot be deleted because employees are still assigned to it.";
        }

        if (lower.contains("tbl_leave_request")
                && lower.contains("tbl_leave_type")) {

            return "This leave type cannot be deleted because there are leave requests using it.";
        }

        return "This record is being used elsewhere and cannot be deleted.";
    }
}
