package com.nailshop.dto.common;

import java.util.List;

public record Page<T>(
    List<T> items,
    int page,
    int pageSize,
    long totalCount,
    int totalPages
) {
    public static final int SIZE = 20;

    // 전체 건수로 실제 페이지 수 계산 (결과 없음은 0페이지)
    public static <T> Page<T> of(List<T> items, int page, long totalCount) {
        int totalPages = Math.toIntExact(
                totalCount / SIZE + (totalCount % SIZE == 0 ? 0 : 1));
        return new Page<>(items, page, SIZE, totalCount, totalPages);
    }
}