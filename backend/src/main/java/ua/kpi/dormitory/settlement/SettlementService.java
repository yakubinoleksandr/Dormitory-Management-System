package ua.kpi.dormitory.settlement;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ua.kpi.dormitory.account.AccountRepository;
import ua.kpi.dormitory.common.ApiException;
import ua.kpi.dormitory.inventory.*;
import ua.kpi.dormitory.security.AccessPolicy;
import ua.kpi.dormitory.security.AuthenticatedUser;

import java.time.LocalDate;
import java.util.List;

/**
 * Поселення та виселення (FR-07, FR-08). Усі зміни — в одній транзакції; порядок блокувань
 * єдиний: акаунт мешканця → заява/договір → кімната (лаб. 2, п. 6.1).
 */
@Service
public class SettlementService {
    private static final LocalDate MIN_DATE = LocalDate.of(2000, 1, 1);
    private static final LocalDate MAX_DATE = LocalDate.of(2100, 12, 31);

    private final AccountRepository accounts;
    private final SettlementApplicationRepository applications;
    private final SettlementRepository settlements;
    private final RoomRepository rooms;
    private final BedRepository beds;
    private final AccessPolicy access;

    public SettlementService(AccountRepository accounts, SettlementApplicationRepository applications,
                             SettlementRepository settlements, RoomRepository rooms, BedRepository beds,
                             AccessPolicy access) {
        this.accounts = accounts;
        this.applications = applications;
        this.settlements = settlements;
        this.rooms = rooms;
        this.beds = beds;
        this.access = access;
    }

    /** Список проживаючих для вибору мешканця на виселення чи переселення (без введення внутрішніх id). */
    @Transactional(readOnly = true)
    public List<SettlementRow> activeSettlements(AuthenticatedUser manager, Long dormitoryId) {
        access.requireManagerOf(manager, dormitoryId);
        return settlements.findActiveRows(dormitoryId);
    }

    @Transactional
    public SettlementDtos.SettlementResponse settle(AuthenticatedUser manager, SettlementDtos.SettleRequest req) {
        validateTerms(req.startDate(), req.endDate());
        Long residentId = applications.findResidentIdById(req.applicationId())
                .orElseThrow(() -> ApiException.notFound("Заявку не знайдено"));

        accounts.lockById(residentId);                                       // 1. акаунт мешканця
        SettlementApplication app = applications.lockById(req.applicationId()) // 2. заява
                .orElseThrow(() -> ApiException.notFound("Заявку не знайдено"));
        access.requireManagerOf(manager, app.getDormitory().getId());
        if (app.getStatus() != ApplicationStatus.PENDING) {
            throw ApiException.conflict("Заява вже розглянута");
        }

        Long roomId = beds.findRoomIdByBedId(req.bedId())
                .orElseThrow(() -> ApiException.notFound("Ліжко-місце не знайдено"));
        Room room = rooms.lockById(roomId)                                   // 3. кімната
                .orElseThrow(() -> ApiException.notFound("Кімнату не знайдено"));
        Bed bed = beds.findById(req.bedId()).orElseThrow();                  // стан місця читається після блокування

        if (!room.getDormitory().getId().equals(app.getDormitory().getId())) {
            throw ApiException.badRequest("Ліжко-місце не належить до гуртожитку заяви");
        }
        if (room.getStatus() == RoomStatus.REPAIR) {
            throw ApiException.conflict("Кімната на ремонті: поселення заборонене");
        }
        if (bed.isOccupied() || settlements.existsByBedIdAndStatus(bed.getId(), SettlementStatus.ACTIVE)) {
            throw ApiException.conflict("Ліжко-місце вже зайняте");
        }
        if (settlements.existsByResidentAccountIdAndStatus(residentId, SettlementStatus.ACTIVE)) {
            throw ApiException.conflict("Мешканець уже має активний договір");
        }
        if (settlements.existsByContractNumber(req.contractNumber())) {
            throw ApiException.conflict("Номер договору вже існує");
        }

        Settlement s = new Settlement();
        s.setApplication(app);
        s.setResidentAccount(app.getResidentAccount());
        s.setBed(bed);
        s.setContractNumber(req.contractNumber());
        s.setStartDate(req.startDate());
        s.setEndDate(req.endDate());
        s.setStatus(SettlementStatus.ACTIVE);
        s = settlements.save(s);

        app.setStatus(ApplicationStatus.APPROVED);   // схвалення і створення договору атомарні
        bed.setOccupied(true);
        refreshRoomStatus(room);
        return toResponse(s);
    }

    @Transactional
    public SettlementDtos.SettlementResponse moveOut(AuthenticatedUser manager, Long settlementId) {
        Long residentId = settlements.findResidentIdById(settlementId)
                .orElseThrow(() -> ApiException.notFound("Договір не знайдено"));
        access.requireManagerOf(manager, settlements.findDormitoryIdById(settlementId).orElseThrow());

        accounts.lockById(residentId);
        Settlement s = settlements.lockById(settlementId)
                .orElseThrow(() -> ApiException.notFound("Договір не знайдено"));
        if (s.getStatus() == SettlementStatus.MOVED_OUT) {
            throw ApiException.conflict("Договір уже закрито");
        }
        Long roomId = settlements.findRoomIdById(settlementId).orElseThrow();
        Room room = rooms.lockById(roomId).orElseThrow();
        Bed bed = beds.findById(s.getBed().getId()).orElseThrow();

        s.setStatus(SettlementStatus.MOVED_OUT);
        bed.setOccupied(false);
        refreshRoomStatus(room);
        return toResponse(s);
    }

    /** Відхилення заяви завідуючою (статус REJECTED). */
    @Transactional
    public SettlementDtos.ApplicationResponse reject(AuthenticatedUser manager, Long applicationId) {
        Long residentId = applications.findResidentIdById(applicationId)
                .orElseThrow(() -> ApiException.notFound("Заявку не знайдено"));
        accounts.lockById(residentId);
        SettlementApplication app = applications.lockById(applicationId)
                .orElseThrow(() -> ApiException.notFound("Заявку не знайдено"));
        access.requireManagerOf(manager, app.getDormitory().getId());
        if (app.getStatus() != ApplicationStatus.PENDING) {
            throw ApiException.conflict("Заява вже розглянута");
        }
        app.setStatus(ApplicationStatus.REJECTED);
        return new SettlementDtos.ApplicationResponse(app.getId(), app.getDormitory().getId(), app.getStatus());
    }

    /**
     * FR-09: зміна термінів проживання — завідуюча свого корпусу або адміністратор (D-09).
     * Статус договору змінюється виселенням; закритий договір не редагується.
     */
    @Transactional
    public SettlementDtos.SettlementResponse updateTerms(AuthenticatedUser actor, Long settlementId,
                                                         SettlementDtos.UpdateTermsRequest req) {
        validateTerms(req.startDate(), req.endDate());
        Long dormitoryId = settlements.findDormitoryIdById(settlementId)
                .orElseThrow(() -> ApiException.notFound("Договір не знайдено"));
        if (!actor.isAdmin()) {
            access.requireManagerOf(actor, dormitoryId);
        }
        Settlement s = settlements.lockById(settlementId).orElseThrow();
        if (s.getStatus() != SettlementStatus.ACTIVE) {
            throw ApiException.conflict("Договір закрито: терміни змінювати не можна");
        }
        s.setStartDate(req.startDate());
        s.setEndDate(req.endDate());
        return toResponse(s);
    }

    /**
     * Переселення в межах гуртожитку (FR-08): змінюється bed_id наявного ACTIVE договору.
     * Блокування: акаунт → договір → кімнати за зростанням id; договір і платежі зберігаються.
     */
    @Transactional
    public SettlementDtos.SettlementResponse changeBed(AuthenticatedUser manager, Long settlementId, Long newBedId) {
        Long residentId = settlements.findResidentIdById(settlementId)
                .orElseThrow(() -> ApiException.notFound("Договір не знайдено"));
        Long dormitoryId = settlements.findDormitoryIdById(settlementId).orElseThrow();
        access.requireManagerOf(manager, dormitoryId);

        accounts.lockById(residentId);
        Settlement s = settlements.lockById(settlementId).orElseThrow();
        if (s.getStatus() != SettlementStatus.ACTIVE) {
            throw ApiException.conflict("Переселити можна лише за активним договором");
        }
        Long oldRoomId = settlements.findRoomIdById(settlementId).orElseThrow();
        Long newRoomId = beds.findRoomIdByBedId(newBedId)
                .orElseThrow(() -> ApiException.notFound("Ліжко-місце не знайдено"));

        Room oldRoom;
        Room newRoom;
        if (oldRoomId.equals(newRoomId)) {
            oldRoom = rooms.lockById(oldRoomId).orElseThrow();
            newRoom = oldRoom;
        } else if (oldRoomId < newRoomId) {
            oldRoom = rooms.lockById(oldRoomId).orElseThrow();
            newRoom = rooms.lockById(newRoomId).orElseThrow();
        } else {
            newRoom = rooms.lockById(newRoomId).orElseThrow();
            oldRoom = rooms.lockById(oldRoomId).orElseThrow();
        }
        Bed oldBed = beds.findById(s.getBed().getId()).orElseThrow();
        Bed newBed = beds.findById(newBedId).orElseThrow();

        if (oldBed.getId().equals(newBed.getId())) {
            throw ApiException.badRequest("Нове місце збігається з поточним");
        }
        if (!newRoom.getDormitory().getId().equals(dormitoryId)) {
            throw ApiException.badRequest("Переселення можливе лише в межах гуртожитку; для іншого корпусу потрібна нова заява");
        }
        if (newRoom.getStatus() == RoomStatus.REPAIR) {
            throw ApiException.conflict("Кімната на ремонті: переселення заборонене");
        }
        if (newBed.isOccupied() || settlements.existsByBedIdAndStatus(newBed.getId(), SettlementStatus.ACTIVE)) {
            throw ApiException.conflict("Ліжко-місце вже зайняте");
        }

        oldBed.setOccupied(false);
        newBed.setOccupied(true);
        s.setBed(newBed);
        refreshRoomStatus(oldRoom);
        if (newRoom != oldRoom) {
            refreshRoomStatus(newRoom);
        }
        return toResponse(s);
    }

    /** Розумний діапазон дат договору: відсікає помилки введення на кшталт 01.12.111111 (D-19). */
    static void validateTerms(LocalDate start, LocalDate end) {
        if (start.isBefore(MIN_DATE) || end.isAfter(MAX_DATE)) {
            throw ApiException.badRequest("Некоректна дата: рік має бути в межах від 2000 до 2100");
        }
        if (start.isAfter(end)) {
            throw ApiException.badRequest("Дата початку проживання не може бути пізнішою за дату завершення");
        }
    }

    private void refreshRoomStatus(Room room) {
        long occupied = beds.countByRoomIdAndOccupiedTrue(room.getId());
        room.setStatus(RoomStatusCalculator.recalculate(room.getStatus(), room.getCapacity(), occupied));
    }

    private static SettlementDtos.SettlementResponse toResponse(Settlement s) {
        return new SettlementDtos.SettlementResponse(s.getId(), s.getApplication().getId(),
                s.getResidentAccount().getId(), s.getBed().getId(), s.getContractNumber(),
                s.getStartDate(), s.getEndDate(), s.getStatus());
    }
}
