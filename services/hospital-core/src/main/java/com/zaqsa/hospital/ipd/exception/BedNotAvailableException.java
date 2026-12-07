package com.zaqsa.hospital.ipd.exception;

import com.zaqsa.hospital.shared.exception.HospitalDomainException;
import org.springframework.http.HttpStatus;

public class BedNotAvailableException extends HospitalDomainException {
    public BedNotAvailableException(String message) {
        super(HttpStatus.CONFLICT, "Bed Not Available", "https://zaqsa.com/errors/bed-not-available", message, null);
    }
}
