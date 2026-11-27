package com.finora.banking.adapter.in.web.exception;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.context.MessageSource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.LocaleResolver;

@Component
public class ErrorResponses {

    private final MessageSource messages;
    private final LocaleResolver locales;
    private final ObjectMapper mapper;

    public ErrorResponses(MessageSource messages, LocaleResolver locales, ObjectMapper mapper) {
        this.messages = messages;
        this.locales = locales;
        this.mapper = mapper;
    }

    public String message(String key, HttpServletRequest request) {
        return messages.getMessage(key, null, locales.resolveLocale(request));
    }

    public ResponseEntity<ApiError> response(ApiErrorCode code, HttpServletRequest request) {
        return response(code, request, List.of());
    }

    public ResponseEntity<ApiError> response(ApiErrorCode code, HttpServletRequest request,
                                            List<ApiError.FieldViolation> details) {
        var builder = ResponseEntity.status(code.status()).contentType(MediaType.APPLICATION_JSON).cacheControl(CacheControl.noStore());
        if (code.status() == HttpStatus.UNAUTHORIZED) {
            builder.header(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        }
        return builder.body(new ApiError(code.name(), message(code.messageKey(), request), List.copyOf(details)));
    }

    public void write(ApiErrorCode code, HttpServletRequest request, HttpServletResponse response) throws IOException {
        ResponseEntity<ApiError> result = response(code, request);
        response.setStatus(code.status().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        result.getHeaders().forEach((name, values) -> values.forEach(value -> response.addHeader(name, value)));
        mapper.writeValue(response.getOutputStream(), result.getBody());
    }
}
