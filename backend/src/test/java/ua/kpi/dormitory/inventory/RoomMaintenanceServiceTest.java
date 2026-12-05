package ua.kpi.dormitory.inventory;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import ua.kpi.dormitory.common.ApiException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** FR-05 (D-03): переведення кімнати на ремонт і повернення з нього. */
class RoomMaintenanceServiceTest {
    private final RoomRepository rooms = mock(RoomRepository.class);
    private final BedRepository beds = mock(BedRepository.class);
    private final RoomMaintenanceService service = new RoomMaintenanceService(rooms, beds);
    private Room room;

    @BeforeEach
    void setUp() {
        Dormitory dormitory = new Dormitory();
        dormitory.setId(1L);
        room = new Room();
        room.setId(5L);
        room.setDormitory(dormitory);
        room.setRoomNumber("101/1");
        room.setCapacity(3);
        room.setStatus(RoomStatus.FREE);
        when(rooms.lockById(5L)).thenReturn(Optional.of(room));
    }

    @Test
    void emptyRoomGoesToRepair() {
        when(beds.countByRoomIdAndOccupiedTrue(5L)).thenReturn(0L);
        assertEquals(RoomStatus.REPAIR, service.setRepair(1L, 5L, true).status());
        assertEquals(RoomStatus.REPAIR, room.getStatus());
    }

    @Test
    void occupiedRoomCannotGoToRepair() {
        when(beds.countByRoomIdAndOccupiedTrue(5L)).thenReturn(2L);
        ApiException e = assertThrows(ApiException.class, () -> service.setRepair(1L, 5L, true));
        assertEquals(HttpStatus.CONFLICT, e.getStatus());
        assertEquals(RoomStatus.FREE, room.getStatus());
    }

    @Test
    void returnFromRepairRecalculatesByOccupancy() {
        room.setStatus(RoomStatus.REPAIR);
        when(beds.countByRoomIdAndOccupiedTrue(5L)).thenReturn(1L);
        InventoryDtos.RoomResponse r = service.setRepair(1L, 5L, false);
        assertEquals(RoomStatus.PARTIAL, r.status());
        assertEquals(2, r.freeBeds());
    }

    @Test
    void returnFromRepairOfWorkingRoomIsConflict() {
        assertEquals(HttpStatus.CONFLICT,
                assertThrows(ApiException.class, () -> service.setRepair(1L, 5L, false)).getStatus());
    }

    @Test
    void roomOfAnotherDormitoryIsNotFound() {
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ApiException.class, () -> service.setRepair(2L, 5L, true)).getStatus());
    }
}
