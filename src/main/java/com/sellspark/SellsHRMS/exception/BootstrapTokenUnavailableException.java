package com.sellspark.SellsHRMS.exception;

/** No bootstrap token is configured on the server. Bootstrap fails closed. */
public class BootstrapTokenUnavailableException extends RuntimeException {
    public BootstrapTokenUnavailableException() {
        super("Bootstrap is not available");
    }
}
