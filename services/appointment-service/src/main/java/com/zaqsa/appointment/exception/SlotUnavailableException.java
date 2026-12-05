package com.zaqsa.appointment.exception;

public class SlotUnavailableException extends RuntimeException {

    public SlotUnavailableException(String message) {
        super(message);
    }

    public SlotUnavailableException(Long slotId) {
        super("Appointment slot is unavailable or full: " + slotId);
    }
}
