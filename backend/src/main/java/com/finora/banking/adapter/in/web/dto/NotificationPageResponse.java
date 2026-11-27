package com.finora.banking.adapter.in.web.dto;

import java.util.List;

public record NotificationPageResponse(List<NotificationResponse> data, PaginationResponse pagination) {}
