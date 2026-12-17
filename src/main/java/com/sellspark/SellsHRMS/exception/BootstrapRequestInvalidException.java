package com.sellspark.SellsHRMS.exception;

/**
 * Phase 5.7-B4-R1: first-super-admin bootstrap request is missing a usable
 * email or password. Thrown before any lock or creation, so a failed
 * attempt leaves no partial records and a clean retry can succeed.
 * The message never contains the supplied email or password value.
 */
public class BootstrapRequestInvalidException extends RuntimeException {

    public BootstrapRequestInvalidException() {
        super("A valid email and password are required");
    }
}
