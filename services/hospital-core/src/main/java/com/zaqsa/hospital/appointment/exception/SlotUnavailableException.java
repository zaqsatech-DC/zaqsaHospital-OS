package com.zaqsa.hospital.appointment.exception;

import com.zaqsa.hospital.shared.exception.HospitalDomainException;
import org.springframework.http.HttpStatus;

public class SlotUnavailableException extends HospitalDomainException {

    public SlotUnavailableException(String message) {
        super(HttpStatus.CONFLICT, "Slot Unavailable", "https://zaqsa.com/errors/slot-unavailable", message, null);
    }

    public SlotUnavailableException(Long slotId) {
        this("Appointment slot is unavailable or full: " + slotId);
    }
}
