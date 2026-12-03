package ua.kpi.dormitory.search;

import ua.kpi.dormitory.settlement.SettlementStatus;

/**
 * Знайдений мешканець. Для студента без договору contractNumber, roomNumber і status — null;
 * dormitoryName — гуртожиток заяви (або null, якщо заяви немає).
 */
public record ResidentHit(Long accountId, String fullName, String contractNumber, String roomNumber,
                          String dormitoryName, SettlementStatus status) { }
