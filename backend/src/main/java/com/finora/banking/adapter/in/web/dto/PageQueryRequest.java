package com.finora.banking.adapter.in.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record PageQueryRequest(
        @Min(value = 0, message = "{validation.pagination}")
        @Max(value = 10000, message = "{validation.pagination}") Integer page,
        @Min(value = 1, message = "{validation.pagination}")
        @Max(value = 100, message = "{validation.pagination}") Integer size) {
    public PageQueryRequest {
        page = page == null ? 0 : page;
        size = size == null ? 20 : size;
    }
}
