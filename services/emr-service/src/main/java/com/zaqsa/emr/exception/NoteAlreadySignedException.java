package com.zaqsa.emr.exception;

public class NoteAlreadySignedException extends RuntimeException {
    public NoteAlreadySignedException(String message) {
        super(message);
    }
}
