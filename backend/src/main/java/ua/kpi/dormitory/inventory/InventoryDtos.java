package ua.kpi.dormitory.inventory;

import jakarta.validation.constraints.*;

public final class InventoryDtos {
    private InventoryDtos() { }

    public record CreateDormitoryRequest(
            @NotBlank(message = "Вкажіть назву або номер гуртожитку")
            @Size(max = 100, message = "Назва гуртожитку — не довше 100 символів") String nameOrNumber,
            @NotBlank(message = "Вкажіть адресу гуртожитку")
            @Size(max = 255, message = "Адреса — не довше 255 символів") String address,
            @NotNull(message = "Вкажіть кількість поверхів")
            @Min(value = 1, message = "Кількість поверхів — від 1 до 50")
            @Max(value = 50, message = "Кількість поверхів — від 1 до 50") Integer totalFloors,
            @NotNull(message = "Оберіть тип планування") LayoutType layoutType) { }

    public record DormitoryResponse(Long id, String nameOrNumber, String address, Integer totalFloors, LayoutType layoutType) { }

    public record GenerateRoomsRequest(
            @Min(value = 1, message = "Кількість поверхів — від 1 до 50")
            @Max(value = 50, message = "Кількість поверхів — від 1 до 50") int floors,
            @Min(value = 0, message = "Кількість блоків на поверсі — від 0 до 99")
            @Max(value = 99, message = "Кількість блоків на поверсі — від 0 до 99") int blocksPerFloor,
            @Min(value = 1, message = "Кількість кімнат на поверсі або в блоці — від 1 до 99")
            @Max(value = 99, message = "Кількість кімнат на поверсі або в блоці — від 1 до 99") int roomsPerUnit,
            @Min(value = 1, message = "Кількість ліжок у кімнаті — від 1 до 4")
            @Max(value = 4, message = "Кількість ліжок у кімнаті — від 1 до 4") int capacity) { }

    public record RoomResponse(Long id, int floor, String roomNumber, String blockName,
                               int capacity, RoomStatus status, long freeBeds) { }

    /** repair = true — перевести на ремонт, false — повернути в експлуатацію. */
    public record RoomStatusRequest(@NotNull(message = "Вкажіть, чи переводити кімнату на ремонт") Boolean repair) { }

    public record BedResponse(Long id, int bedNumber, boolean occupied) { }
}
