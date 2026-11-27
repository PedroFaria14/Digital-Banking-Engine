package com.finora.banking.adapter.in.web.dto;

import com.finora.banking.application.model.PageResult;

public record PaginationResponse(int page, int size, long totalElements, long totalPages) {
    public static PaginationResponse from(PageResult<?> result) {
        return new PaginationResponse(result.page(), result.size(), result.totalElements(), result.totalPages());
    }
}
