package com.zaqsa.hospital.ipd.exception;

import com.zaqsa.hospital.shared.exception.HospitalDomainException;
import org.springframework.http.HttpStatus;

public class BedCleaningPendingException extends HospitalDomainException {
    public BedCleaningPendingException(String message) {
        super(HttpStatus.PRECONDITION_FAILED, "Bed Cleaning Verification Pending", "https://zaqsa.com/errors/bed-cleaning-pending", message, null);
    }
}
