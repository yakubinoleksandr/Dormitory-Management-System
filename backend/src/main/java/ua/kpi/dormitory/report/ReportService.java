package ua.kpi.dormitory.report;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ua.kpi.dormitory.common.ApiException;
import ua.kpi.dormitory.inventory.DormitoryRepository;
import ua.kpi.dormitory.security.AccessPolicy;
import ua.kpi.dormitory.security.AuthenticatedUser;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * FR-18: списки проживаючих і вільних місць у JSON та експорт у Excel/PDF.
 * Список боржників не формується: у схемі БД немає тарифів і нарахувань (лаб. 2, п. 10.2).
 */
@Service
public class ReportService {
    private final ReportRepository reports;
    private final AccessPolicy access;
    private final DormitoryRepository dormitories;
    private final Map<String, ReportExporter> exporters = new HashMap<>();

    public ReportService(ReportRepository reports, AccessPolicy access, List<ReportExporter> exporterBeans,
                         DormitoryRepository dormitories) {
        this.dormitories = dormitories;
        this.reports = reports;
        this.access = access;
        exporterBeans.forEach(e -> exporters.put(e.format(), e));
    }

    @Transactional(readOnly = true)
    public List<ResidentRow> residents(AuthenticatedUser manager, Long dormitoryId) {
        access.requireManagerOf(manager, dormitoryId);
        return reports.activeResidents(dormitoryId);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> freeBeds(AuthenticatedUser manager, Long dormitoryId) {
        access.requireManagerOf(manager, dormitoryId);
        return reports.freeBeds(dormitoryId).stream().map(row -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("floor", row[0]);
            m.put("blockName", row[1]);
            m.put("roomNumber", row[2]);
            m.put("bedNumber", row[3]);
            return m;
        }).toList();
    }

    public ReportExporter exporter(String format) {
        ReportExporter exporter = exporters.get(format == null ? "" : format.toLowerCase());
        if (exporter == null) {
            throw ApiException.badRequest("Підтримувані формати: " + String.join(", ", exporters.keySet()));
        }
        return exporter;
    }

    /** @param type residents | free-beds */
    @Transactional(readOnly = true)
    public ReportTable table(AuthenticatedUser manager, Long dormitoryId, String type) {
        access.requireManagerOf(manager, dormitoryId);
        String dormitory = dormitories.findById(dormitoryId)
                .orElseThrow(() -> ApiException.notFound("Гуртожиток не знайдено")).getNameOrNumber();
        String date = LocalDate.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy"));
        return switch (type) {
            case "residents" -> {
                List<ResidentRow> rows = reports.activeResidents(dormitoryId);
                yield new ReportTable("Список проживаючих — " + dormitory + ", " + date,
                        List.of("Усього проживає: " + rows.size()),
                        List.of("Договір", "ПІБ", "Кімната", "Ліжко"),
                        rows.stream()
                                .map(r -> List.of(r.contractNumber(), r.fullName(), r.roomNumber(), String.valueOf(r.bedNumber())))
                                .toList());
            }
            case "free-beds" -> freeBedsTable(dormitoryId, dormitory, date);
            default -> throw ApiException.badRequest("Невідомий тип звіту: " + type + " (residents, free-beds)");
        };
    }

    /**
     * D-16: замість плаского «Кімната | Ліжко» на десятки сторінок — одна строка на кімнату (поверх, блок,
     * кількість і номери вільних ліжок) і підсумки завантаженості по поверхах.
     */
    private ReportTable freeBedsTable(Long dormitoryId, String dormitory, String date) {
        Map<String, List<Object[]>> byRoom = new LinkedHashMap<>();   // порядок: поверх, кімната (з запиту)
        for (Object[] r : reports.freeBeds(dormitoryId)) {
            byRoom.computeIfAbsent(r[0] + "|" + r[2], k -> new ArrayList<>()).add(r);
        }
        Map<Integer, int[]> byFloor = new TreeMap<>();                 // поверх → [місць, кімнат]
        List<List<String>> rows = new ArrayList<>();
        for (List<Object[]> beds : byRoom.values()) {
            Object[] first = beds.get(0);
            int floor = ((Number) first[0]).intValue();
            int[] acc = byFloor.computeIfAbsent(floor, f -> new int[2]);
            acc[0] += beds.size();
            acc[1]++;
            rows.add(List.of(String.valueOf(floor), first[1] == null ? "—" : String.valueOf(first[1]),
                    String.valueOf(first[2]), String.valueOf(beds.size()),
                    beds.stream().map(b -> String.valueOf(b[3])).collect(Collectors.joining(", "))));
        }
        int totalBeds = byFloor.values().stream().mapToInt(a -> a[0]).sum();
        List<String> summary = new ArrayList<>();
        summary.add("Усього вільних місць: " + totalBeds + " у " + byRoom.size() + " кімнатах (кімнати на ремонті не враховано)");
        byFloor.forEach((floor, a) -> summary.add("Поверх " + floor + ": " + a[0] + " місць у " + a[1] + " кімнатах"));
        return new ReportTable("Вільні ліжко-місця — " + dormitory + ", " + date, summary,
                List.of("Поверх", "Блок", "Кімната", "Вільних місць", "Номери ліжок"), rows);
    }
}
