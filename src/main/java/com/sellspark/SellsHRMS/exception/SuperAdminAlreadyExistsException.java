package com.sellspark.SellsHRMS.exception;

/** A super admin already exists, so first-admin bootstrap is closed. */
public class SuperAdminAlreadyExistsException extends RuntimeException {
    public SuperAdminAlreadyExistsException() {
        super("Super admin already exists");
    }
}
