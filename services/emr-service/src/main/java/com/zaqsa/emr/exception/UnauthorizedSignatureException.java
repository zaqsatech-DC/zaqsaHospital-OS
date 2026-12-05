package com.zaqsa.emr.exception;

public class UnauthorizedSignatureException extends RuntimeException {
    public UnauthorizedSignatureException(String message) {
        super(message);
    }
}
