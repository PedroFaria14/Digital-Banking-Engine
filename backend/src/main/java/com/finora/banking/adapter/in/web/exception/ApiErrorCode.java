package com.finora.banking.adapter.in.web.exception;

import org.springframework.http.HttpStatus;

public enum ApiErrorCode {
    VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "error.validation"),
    AUTH_INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "error.invalid_credentials"),
    AUTHENTICATION_REQUIRED(HttpStatus.UNAUTHORIZED, "error.authentication_required"),
    AUTH_INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "error.invalid_token"),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "error.access_denied"),
    USER_EMAIL_ALREADY_EXISTS(HttpStatus.CONFLICT, "error.email_exists"),
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "error.user_not_found"),
    AUTH_RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "error.rate_limited"),
    DATABASE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "error.database_unavailable"),
    HTTP_METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "error.method_not_allowed"),
    HTTP_NOT_ACCEPTABLE(HttpStatus.NOT_ACCEPTABLE, "error.not_acceptable"),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "error.unsupported_media_type"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "error.internal"),
    ACCOUNT_NOT_FOUND(HttpStatus.NOT_FOUND, "error.account_not_found"),
    ACCOUNT_INACTIVE(HttpStatus.CONFLICT, "error.account_inactive"),
    ACCOUNT_INSUFFICIENT_FUNDS(HttpStatus.CONFLICT, "error.insufficient_funds"),
    ACCOUNT_BALANCE_LIMIT_EXCEEDED(HttpStatus.CONFLICT, "error.balance_limit"),
    TRANSACTION_CONFLICT(HttpStatus.CONFLICT, "error.transaction_conflict"),
    IDEMPOTENCY_KEY_REUSED(HttpStatus.CONFLICT, "error.idempotency_reused"),
    NOTIFICATION_NOT_FOUND(HttpStatus.NOT_FOUND, "error.notification_not_found");

    private final HttpStatus status;
    private final String messageKey;

    ApiErrorCode(HttpStatus status, String messageKey) {
        this.status = status;
        this.messageKey = messageKey;
    }

    public HttpStatus status() { return status; }
    public String messageKey() { return messageKey; }
}
