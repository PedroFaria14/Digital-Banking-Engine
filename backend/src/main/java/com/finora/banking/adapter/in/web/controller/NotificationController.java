package com.finora.banking.adapter.in.web.controller;

import com.finora.banking.adapter.in.web.dto.MarkNotificationReadRequest;
import com.finora.banking.adapter.in.web.dto.NotificationPageResponse;
import com.finora.banking.adapter.in.web.dto.NotificationResponse;
import com.finora.banking.adapter.in.web.dto.PageQueryRequest;
import com.finora.banking.adapter.in.web.dto.PaginationResponse;
import com.finora.banking.application.model.PageQuery;
import com.finora.banking.application.port.in.ListNotificationsUseCase;
import com.finora.banking.application.port.in.MarkNotificationReadUseCase;
import com.finora.banking.domain.model.Notification;
import jakarta.validation.Valid;
import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/notifications", produces = MediaType.APPLICATION_JSON_VALUE)
public class NotificationController {
    private final ListNotificationsUseCase listing;
    private final MarkNotificationReadUseCase reading;
    private final MessageSource messages;

    public NotificationController(ListNotificationsUseCase listing, MarkNotificationReadUseCase reading, MessageSource messages) {
        this.listing = listing;
        this.reading = reading;
        this.messages = messages;
    }

    @GetMapping
    public ResponseEntity<NotificationPageResponse> list(@Valid @ModelAttribute PageQueryRequest request, Locale locale) {
        var page = listing.listOwnNotifications(new PageQuery(request.page(), request.size()));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new NotificationPageResponse(
                page.items().stream().map(notification -> present(notification, locale)).toList(), PaginationResponse.from(page)));
    }

    @PatchMapping(path = "/{id}/read", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<NotificationResponse> read(@PathVariable long id, @RequestBody MarkNotificationReadRequest request, Locale locale) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(present(reading.markOwnNotificationRead(id), locale));
    }

    private NotificationResponse present(Notification notification, Locale locale) {
        String text = messages.getMessage(notification.message(), null, notification.message(), locale);
        return NotificationResponse.from(notification, text);
    }
}
