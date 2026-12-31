package com.hirepilot.backend.service;

public class PasswordResetDeliveryException extends RuntimeException {

    public PasswordResetDeliveryException() {
        super("Password reset email delivery failed.");
    }
}
