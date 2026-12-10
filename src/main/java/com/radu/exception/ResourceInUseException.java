package com.radu.exception;

/** The resource cannot be deleted or changed because other records still refer to it (HTTP 409). */
public class ResourceInUseException extends Exception {

    public ResourceInUseException(String msg) {
        super(msg);
    }
}
