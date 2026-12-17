package com.sellspark.SellsHRMS.exception;

/** The supplied bootstrap token is missing or does not match. Never carries token material. */
public class BootstrapTokenInvalidException extends RuntimeException {
    public BootstrapTokenInvalidException() {
        super("Bootstrap token is invalid");
    }
}
