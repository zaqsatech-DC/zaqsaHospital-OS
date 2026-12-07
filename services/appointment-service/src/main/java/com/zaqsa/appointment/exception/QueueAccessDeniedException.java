package com.zaqsa.appointment.exception;

public class QueueAccessDeniedException extends RuntimeException {
    public QueueAccessDeniedException(String message) {
        super(message);
    }
}
