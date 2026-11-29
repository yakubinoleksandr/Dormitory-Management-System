package ua.kpi.dormitory.settlement;

import java.time.LocalDate;

/** Рядок списку проживаючих для завідуючої: id договору потрібен лише клієнту «під капотом». */
public record SettlementRow(Long id, String contractNumber, Long residentAccountId, String fullName,
                            String roomNumber, int bedNumber, LocalDate startDate, LocalDate endDate) { }
