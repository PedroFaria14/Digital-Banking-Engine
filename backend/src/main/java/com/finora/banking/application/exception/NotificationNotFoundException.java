package com.finora.banking.application.exception;

public final class NotificationNotFoundException extends RuntimeException {
    public NotificationNotFoundException() { super("Notification was not found"); }
}
