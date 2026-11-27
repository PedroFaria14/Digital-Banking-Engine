package com.finora.banking.adapter.in.web.exception;

import com.finora.banking.application.exception.AuthenticationRequiredException;
import com.finora.banking.application.exception.InvalidCredentialsException;
import com.finora.banking.application.exception.UserNotFoundException;
import com.finora.banking.domain.exception.EmailAlreadyExistsException;
import com.finora.banking.application.exception.AccountAccessDeniedException;
import com.finora.banking.application.exception.AccountNotFoundException;
import com.finora.banking.application.exception.IdempotencyKeyReusedException;
import com.finora.banking.application.exception.InvalidInputException;
import com.finora.banking.application.exception.NotificationAccessDeniedException;
import com.finora.banking.application.exception.NotificationNotFoundException;
import com.finora.banking.domain.exception.BalanceLimitExceededException;
import com.finora.banking.domain.exception.InactiveAccountException;
import com.finora.banking.domain.exception.InsufficientFundsException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Comparator;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.TransactionTimedOutException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(ApiExceptionHandler.class);
    private final ErrorResponses errors;

    public ApiExceptionHandler(ErrorResponses errors) {
        this.errors = errors;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> validation(MethodArgumentNotValidException exception, HttpServletRequest request) {
        var details = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> new ApiError.FieldViolation(error.getField(), error.isBindingFailure()
                        ? errors.message(validationKey(error.getField()), request) : error.getDefaultMessage()))
                .distinct().sorted(Comparator.comparing(ApiError.FieldViolation::field)).toList();
        return errors.response(ApiErrorCode.VALIDATION_ERROR, request, details);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiError> invalidBody(Exception exception, HttpServletRequest request) {
        return errors.response(ApiErrorCode.VALIDATION_ERROR, request,
                List.of(new ApiError.FieldViolation("body", errors.message("validation.body", request))));
    }

    @ExceptionHandler(InvalidInputException.class)
    ResponseEntity<ApiError> invalidInput(InvalidInputException exception, HttpServletRequest request) {
        return errors.response(ApiErrorCode.VALIDATION_ERROR, request,
                List.of(new ApiError.FieldViolation(exception.field(), errors.message(validationKey(exception.field()), request))));
    }

    private String validationKey(String field) {
        return switch (field) {
            case "amount" -> "validation.amount";
            case "page", "size" -> "validation.pagination";
            case "idempotencyKey" -> "validation.idempotency";
            case "id" -> "validation.id";
            case "from", "to" -> "validation.period";
            case "type" -> "validation.transaction_type";
            case "sourceAccountId", "destinationAccountId" -> "validation.transaction";
            default -> "validation.body";
        };
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    ResponseEntity<ApiError> missingHeader(HttpServletRequest request) {
        return invalidInput(new InvalidInputException("idempotencyKey"), request);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ApiError> invalidPath(MethodArgumentTypeMismatchException exception, HttpServletRequest request) {
        return invalidInput(new InvalidInputException("id"), request);
    }

    @ExceptionHandler({AccountAccessDeniedException.class, NotificationAccessDeniedException.class})
    ResponseEntity<ApiError> accountAccess(HttpServletRequest request) {
        return errors.response(ApiErrorCode.ACCESS_DENIED, request);
    }

    @ExceptionHandler(AccountNotFoundException.class)
    ResponseEntity<ApiError> accountMissing(HttpServletRequest request) {
        return errors.response(ApiErrorCode.ACCOUNT_NOT_FOUND, request);
    }

    @ExceptionHandler(NotificationNotFoundException.class)
    ResponseEntity<ApiError> notificationMissing(HttpServletRequest request) {
        return errors.response(ApiErrorCode.NOTIFICATION_NOT_FOUND, request);
    }

    @ExceptionHandler(InactiveAccountException.class)
    ResponseEntity<ApiError> inactiveAccount(HttpServletRequest request) {
        return errors.response(ApiErrorCode.ACCOUNT_INACTIVE, request);
    }

    @ExceptionHandler(InsufficientFundsException.class)
    ResponseEntity<ApiError> insufficientFunds(HttpServletRequest request) {
        return errors.response(ApiErrorCode.ACCOUNT_INSUFFICIENT_FUNDS, request);
    }

    @ExceptionHandler(BalanceLimitExceededException.class)
    ResponseEntity<ApiError> balanceLimit(HttpServletRequest request) {
        return errors.response(ApiErrorCode.ACCOUNT_BALANCE_LIMIT_EXCEEDED, request);
    }

    @ExceptionHandler(IdempotencyKeyReusedException.class)
    ResponseEntity<ApiError> idempotency(HttpServletRequest request) {
        return errors.response(ApiErrorCode.IDEMPOTENCY_KEY_REUSED, request);
    }

    @ExceptionHandler({OptimisticLockingFailureException.class, PessimisticLockingFailureException.class,
            QueryTimeoutException.class, TransactionTimedOutException.class})
    ResponseEntity<ApiError> concurrentConflict(HttpServletRequest request) {
        return errors.response(ApiErrorCode.TRANSACTION_CONFLICT, request);
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    ResponseEntity<ApiError> credentials(HttpServletRequest request) {
        return errors.response(ApiErrorCode.AUTH_INVALID_CREDENTIALS, request);
    }

    @ExceptionHandler(AuthenticationRequiredException.class)
    ResponseEntity<ApiError> authentication(HttpServletRequest request) {
        return errors.response(ApiErrorCode.AUTHENTICATION_REQUIRED, request);
    }

    @ExceptionHandler(EmailAlreadyExistsException.class)
    ResponseEntity<ApiError> duplicateEmail(HttpServletRequest request) {
        return errors.response(ApiErrorCode.USER_EMAIL_ALREADY_EXISTS, request);
    }

    @ExceptionHandler(UserNotFoundException.class)
    ResponseEntity<ApiError> userNotFound(HttpServletRequest request) {
        return errors.response(ApiErrorCode.USER_NOT_FOUND, request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<ApiError> method(HttpRequestMethodNotSupportedException exception, HttpServletRequest request) {
        var response = errors.response(ApiErrorCode.HTTP_METHOD_NOT_ALLOWED, request);
        var headers = new HttpHeaders();
        headers.putAll(response.getHeaders());
        if (exception.getSupportedHttpMethods() != null) {
            headers.setAllow(exception.getSupportedHttpMethods());
        }
        return ResponseEntity.status(response.getStatusCode()).headers(headers).body(response.getBody());
    }

    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    ResponseEntity<ApiError> accept(HttpServletRequest request) {
        return errors.response(ApiErrorCode.HTTP_NOT_ACCEPTABLE, request);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<ApiError> mediaType(HttpServletRequest request) {
        return errors.response(ApiErrorCode.UNSUPPORTED_MEDIA_TYPE, request);
    }

    @ExceptionHandler({DataAccessResourceFailureException.class, CannotCreateTransactionException.class})
    ResponseEntity<ApiError> database(Exception exception, HttpServletRequest request) {
        LOGGER.error("Database unavailable: exceptionType={}", exception.getClass().getSimpleName());
        return errors.response(ApiErrorCode.DATABASE_UNAVAILABLE, request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> unexpected(Exception exception, HttpServletRequest request) {
        // Do not log raw exception messages or stack traces containing SQL/credential values.
        LOGGER.error("Request failed: exceptionType={}", exception.getClass().getSimpleName());
        return errors.response(ApiErrorCode.INTERNAL_ERROR, request);
    }
}
