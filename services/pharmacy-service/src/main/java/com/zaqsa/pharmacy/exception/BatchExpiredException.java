package com.zaqsa.pharmacy.exception;

public class BatchExpiredException extends RuntimeException {
    public BatchExpiredException(String message) {
        super(message);
    }
}
