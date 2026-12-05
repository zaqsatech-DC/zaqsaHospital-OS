package com.zaqsa.billing.exception;

public class InsufficientAuthorizationException extends RuntimeException {
    public InsufficientAuthorizationException(String message) {
        super(message);
    }
}
