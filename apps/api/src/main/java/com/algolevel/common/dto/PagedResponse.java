package com.algolevel.common.dto;

import java.util.List;

public record PagedResponse<T>(
    List<T> content,
    int page,
    int size,
    long totalElements,
    int totalPages,
    boolean last
) {
    public static <T> PagedResponse<T> of(List<T> content, int page, int size, long totalElements) {
        int totalPages = size == 0 ? 1 : (int) Math.ceil((double) totalElements / (double) size);
        boolean isLast = (page + 1) >= totalPages;
        return new PagedResponse<>(content, page, size, totalElements, totalPages, isLast);
    }
}

