package com.zaqsa.hospital.emr.exception;

import com.zaqsa.hospital.shared.exception.HospitalDomainException;
import org.springframework.http.HttpStatus;

public class NoteAlreadySignedException extends HospitalDomainException {
    public NoteAlreadySignedException(String message) {
        super(HttpStatus.CONFLICT, "Clinical Note Already Signed", "https://zaqsa.com/errors/note-already-signed", message, null);
    }
}
