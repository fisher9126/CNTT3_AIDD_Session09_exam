package com.pawcare.dto;

public record DailyReportResponse(
    String date,
    KennelCapacity smallCapacity,
    KennelCapacity largeCapacity,
    long completedCount,
    long grossRevenue,
    long totalRescheduleFee,
    long totalDiscount,
    long netRevenue) {
  public record KennelCapacity(long used, long available, int capacity) {}
}
