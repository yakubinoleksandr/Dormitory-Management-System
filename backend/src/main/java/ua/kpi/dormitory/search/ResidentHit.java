package ua.kpi.dormitory.search;

import ua.kpi.dormitory.settlement.SettlementStatus;

import java.time.LocalDate;

/**
 * Знайдений мешканець. Для студента без договору contractNumber, roomNumber і status — null;
 * dormitoryName — гуртожиток заяви (або null, якщо заяви немає).
 */
public record ResidentHit(Long accountId, String fullName, String contractNumber, String roomNumber,
                          String dormitoryName, SettlementStatus status,
                          Long settlementId, LocalDate startDate, LocalDate endDate) {

    /** Студент без договору: є лише ПІБ і, можливо, гуртожиток заяви. */
    static ResidentHit withoutSettlement(Long accountId, String fullName, String dormitoryName) {
        return new ResidentHit(accountId, fullName, null, null, dormitoryName, null, null, null, null);
    }
}
