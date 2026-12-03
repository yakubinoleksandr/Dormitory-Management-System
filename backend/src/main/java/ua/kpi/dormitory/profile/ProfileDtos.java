package ua.kpi.dormitory.profile;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class ProfileDtos {
    private ProfileDtos() { }

    public record UpdateProfileRequest(
            @NotBlank(message = "Вкажіть ПІБ мешканця")
            @Size(max = 150, message = "ПІБ — не довше 150 символів") String fullName,
            @Min(value = 1, message = "Курс — від 1 до 6") @Max(value = 6, message = "Курс — від 1 до 6") Integer course,
            @Size(max = 20, message = "Назва групи — не довше 20 символів") String groupName,
            @Size(max = 20, message = "Телефон — не довше 20 символів") String phone,
            @Size(max = 1000, message = "Інформація про пільги — не довше 1000 символів") String benefitsInfo) { }

    public record ProfileResponse(Long accountId, String fullName, Integer course, String groupName,
                                  String phone, String benefitsInfo) { }
}
