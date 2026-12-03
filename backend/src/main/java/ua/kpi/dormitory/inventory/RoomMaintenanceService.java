package ua.kpi.dormitory.inventory;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ua.kpi.dormitory.common.ApiException;

/**
 * FR-05: переведення кімнати в режим ремонту (сірий статус REPAIR) і повернення з нього.
 * Кімната на ремонті не бере участі в поселенні й переселенні та не потрапляє у вільні місця.
 */
@Service
public class RoomMaintenanceService {
    private final RoomRepository rooms;
    private final BedRepository beds;

    public RoomMaintenanceService(RoomRepository rooms, BedRepository beds) {
        this.rooms = rooms;
        this.beds = beds;
    }

    @Transactional
    public InventoryDtos.RoomResponse setRepair(Long dormitoryId, Long roomId, boolean repair) {
        Room room = rooms.lockById(roomId)   // той самий замок, що й під час поселення: стан місць не зміниться паралельно
                .orElseThrow(() -> ApiException.notFound("Кімнату не знайдено"));
        if (!room.getDormitory().getId().equals(dormitoryId)) {
            throw ApiException.notFound("Кімнату не знайдено");
        }
        long occupied = beds.countByRoomIdAndOccupiedTrue(roomId);
        if (repair) {
            if (room.getStatus() == RoomStatus.REPAIR) {
                throw ApiException.conflict("Кімната вже на ремонті");
            }
            if (occupied > 0) {
                throw ApiException.conflict("У кімнаті проживає мешканців: " + occupied
                        + ". Спочатку переселіть їх, потім переведіть кімнату на ремонт");
            }
            room.setStatus(RoomStatus.REPAIR);
        } else {
            if (room.getStatus() != RoomStatus.REPAIR) {
                throw ApiException.conflict("Кімната не перебуває на ремонті");
            }
            // FREE як «попередній» стан, щоб калькулятор перерахував статус за фактичною зайнятістю
            room.setStatus(RoomStatusCalculator.recalculate(RoomStatus.FREE, room.getCapacity(), occupied));
        }
        return new InventoryDtos.RoomResponse(room.getId(), room.getFloor(), room.getRoomNumber(), room.getBlockName(),
                room.getCapacity(), room.getStatus(), room.getCapacity() - occupied);
    }
}
