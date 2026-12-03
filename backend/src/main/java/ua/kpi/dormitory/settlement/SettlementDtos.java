package ua.kpi.dormitory.settlement;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public final class SettlementDtos {
    private SettlementDtos() { }

    public record CreateApplicationRequest(@NotNull Long dormitoryId) { }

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
