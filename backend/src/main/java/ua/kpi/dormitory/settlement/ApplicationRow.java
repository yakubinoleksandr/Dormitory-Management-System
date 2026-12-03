package ua.kpi.dormitory.settlement;

import java.time.LocalDateTime;

/** Рядок списку заяв для завідуючої: разом із курсом, групою і пільгами, щоб розглянути заяву (FR-06, FR-07). */
public record ApplicationRow(Long id, Long residentAccountId, String fullName,
                             ApplicationStatus status, LocalDateTime createdAt,
                             Integer course, String groupName, String benefitsInfo) { }
