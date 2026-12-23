package com.bankiq.common.exception;

public class DuplicateResourceException extends RuntimeException {

    public DuplicateResourceException() {
        super("Registration conflicts with an existing email or phone number.");
    }
}
