package com.sellspark.SellsHRMS.exception.core;

import org.springframework.http.HttpStatus;

import lombok.Getter;

/**
 * Base exception class for all custom exceptions
 */
@Getter
public class HRMSException extends RuntimeException {

    private final String errorCode;
    private final HttpStatus httpStatus;

    public HRMSException(String message) {
        super(message);
        this.errorCode = "HRMS-0001";
        this.httpStatus = HttpStatus.INTERNAL_SERVER_ERROR;
    }

    public HRMSException(String message, String errorCode) {
        super(message);
        this.errorCode = errorCode;
        this.httpStatus = HttpStatus.INTERNAL_SERVER_ERROR;
    }

    public HRMSException(String message, String errorCode, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
        this.httpStatus = HttpStatus.INTERNAL_SERVER_ERROR;
    }


    public HRMSException(String message, String errorCode, HttpStatus httpStatus) {
        super(message);
        this.errorCode = errorCode;
        this.httpStatus = httpStatus;
    }

    public HRMSException(String message, String errorCode, HttpStatus httpStatus, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
        this.httpStatus = httpStatus;
    }

    public HRMSException(String message, String errorCode, HttpStatus httpStatus, Throwable cause,
            boolean enableSuppression, boolean writableStackTrace) {
        super(message, cause, enableSuppression, writableStackTrace);
        this.errorCode = errorCode;
        this.httpStatus = httpStatus;
    }

    public HRMSException(String message, String errorCode, HttpStatus httpStatus, boolean enableSuppression,
            boolean writableStackTrace, Throwable cause) {
        super(message, cause, enableSuppression, writableStackTrace);
        this.errorCode = errorCode;
        this.httpStatus = httpStatus;
    }

}
