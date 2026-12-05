package ua.kpi.dormitory.report;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import ua.kpi.dormitory.common.ApiException;
import ua.kpi.dormitory.inventory.Dormitory;
import ua.kpi.dormitory.inventory.DormitoryRepository;
import ua.kpi.dormitory.security.AccessPolicy;
import ua.kpi.dormitory.security.AuthenticatedUser;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** FR-18 (D-16): вміст звітів і експорт у PDF/XLSX. */
class ReportServiceTest {
    private static final AuthenticatedUser MANAGER = new AuthenticatedUser(2L, "manager", "ROLE_MANAGER");
    private final ReportRepository reports = mock(ReportRepository.class);
    private final DormitoryRepository dormitories = mock(DormitoryRepository.class);
    private final ReportService service = new ReportService(reports, mock(AccessPolicy.class),
            List.of(new PdfReportExporter(), new XlsxReportExporter()), dormitories);

    private void dormitory(String name) {
        Dormitory d = new Dormitory();
        d.setId(1L);
        d.setNameOrNumber(name);
        when(dormitories.findById(1L)).thenReturn(Optional.of(d));
    }

    @Test
    void freeBedsAreGroupedByRoomWithFloorSummary() {
        dormitory("Гуртожиток №19");
        when(reports.freeBeds(1L)).thenReturn(List.of(
                new Object[]{1, "101", "101/1", 1},
                new Object[]{1, "101", "101/1", 2},
                new Object[]{2, "201", "201/1", 3}));

        ReportTable t = service.table(MANAGER, 1L, "free-beds");

        assertTrue(t.title().contains("Гуртожиток №19"));
        assertEquals(List.of("Поверх", "Блок", "Кімната", "Вільних місць", "Номери ліжок"), t.headers());
        assertEquals(2, t.rows().size());
        assertEquals(List.of("1", "101", "101/1", "2", "1, 2"), t.rows().get(0));
        assertTrue(t.summary().get(0).startsWith("Усього вільних місць: 3 у 2 кімнатах"));
        assertTrue(t.summary().contains("Поверх 1: 2 місць у 1 кімнатах"));
        assertTrue(t.summary().contains("Поверх 2: 1 місць у 1 кімнатах"));
    }

    @Test
    void corridorRoomHasDashInsteadOfBlock() {
        dormitory("Коридорний");
        when(reports.freeBeds(1L)).thenReturn(List.<Object[]>of(new Object[]{3, null, "305", 4}));
        assertEquals("—", service.table(MANAGER, 1L, "free-beds").rows().get(0).get(1));
    }

    @Test
    void residentsReportHasTotal() {
        dormitory("Гуртожиток №19");
        when(reports.activeResidents(1L)).thenReturn(List.of(new ResidentRow("К-001", "Іваненко Іван", "101/1", 1)));
        ReportTable t = service.table(MANAGER, 1L, "residents");
        assertEquals(List.of("Усього проживає: 1"), t.summary());
        assertEquals(List.of("К-001", "Іваненко Іван", "101/1", "1"), t.rows().get(0));
    }

    @Test
    void unknownTypeAndFormatAreBadRequests() {
        dormitory("X");
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ApiException.class, () -> service.table(MANAGER, 1L, "debtors")).getStatus());
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ApiException.class, () -> service.exporter("docx")).getStatus());
    }

    @Test
    void exportersProduceValidFiles() {
        ReportTable table = new ReportTable("Тест", List.of("Підсумок"), List.of("A", "B"), List.of(List.of("кирилиця", "1")));
        byte[] pdf = service.exporter("pdf").export(table);
        byte[] xlsx = service.exporter("XLSX").export(table);
        assertEquals("%PDF", new String(pdf, 0, 4));
        assertEquals('P', xlsx[0]);
        assertEquals('K', xlsx[1]);
    }
}
