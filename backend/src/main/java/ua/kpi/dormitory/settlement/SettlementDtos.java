package ua.kpi.dormitory.settlement;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public final class SettlementDtos {
    private SettlementDtos() { }

    /**
     * FR-06: студент обирає гуртожиток і може одразу уточнити курс, групу, телефон і пільги.
     * Незаповнені (null) поля профілю не змінюються.
     */
    public record CreateApplicationRequest(
            @NotNull(message = "Оберіть гуртожиток") Long dormitoryId,
            @Min(value = 1, message = "Курс — від 1 до 6") @Max(value = 6, message = "Курс — від 1 до 6") Integer course,
            @Size(max = 20, message = "Назва групи — не довше 20 символів") String groupName,
            @Size(max = 20, message = "Телефон — не довше 20 символів") String phone,
            @Size(max = 1000, message = "Інформація про пільги — не довше 1000 символів") String benefitsInfo) { }

    public record ApplicationResponse(Long id, Long dormitoryId, ApplicationStatus status) { }

    public record SettleRequest(
            @NotNull(message = "Оберіть заяву студента") Long applicationId,
            @NotNull(message = "Оберіть ліжко-місце") Long bedId,
            @NotBlank(message = "Вкажіть номер договору")
            @Size(max = 50, message = "Номер договору — не довше 50 символів") String contractNumber,
            @NotNull(message = "Вкажіть дату початку проживання") LocalDate startDate,
            @NotNull(message = "Вкажіть дату завершення проживання") LocalDate endDate) { }

    public record SettlementResponse(Long id, Long applicationId, Long residentAccountId, Long bedId,
                                     String contractNumber, LocalDate startDate, LocalDate endDate,
                                     SettlementStatus status) { }

    public record UpdateTermsRequest(
            @NotNull(message = "Вкажіть дату початку проживання") LocalDate startDate,
            @NotNull(message = "Вкажіть дату завершення проживання") LocalDate endDate) { }
}
