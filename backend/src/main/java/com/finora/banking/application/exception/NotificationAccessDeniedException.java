package com.finora.banking.application.exception;

public final class NotificationAccessDeniedException extends RuntimeException {
    public NotificationAccessDeniedException() { super("Notification does not belong to the authenticated user"); }
}
