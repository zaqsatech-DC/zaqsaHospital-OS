package com.zaqsa.lab.exception;

public class CriticalNotAcknowledgedException extends RuntimeException {
    public CriticalNotAcknowledgedException(String message) {
        super(message);
    }
}
