package com.finora.banking.application.model;

import java.util.List;

public record PageResult<T>(List<T> items, int page, int size, long totalElements) {
    public PageResult {
        new PageQuery(page, size);
        items = List.copyOf(items);
        if (items.size() > size || totalElements < 0) {
            throw new IllegalArgumentException("Invalid page result");
        }
    }

    public long totalPages() {
        return Math.ceilDiv(totalElements, (long) size);
    }
}
