package com.nailshop.dto.reservation;

// 대시보드에 표시되는 상태별 집계
public record StatusCount(String status, long count) {}