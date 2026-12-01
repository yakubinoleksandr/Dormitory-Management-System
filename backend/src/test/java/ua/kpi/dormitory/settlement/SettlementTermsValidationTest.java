package ua.kpi.dormitory.settlement;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import ua.kpi.dormitory.common.ApiException;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/** FR-07, FR-09 (D-19): межі дат договору. */
class SettlementTermsValidationTest {
    private static void ok(String start, String end) {
        assertDoesNotThrow(() -> SettlementService.validateTerms(LocalDate.parse(start), LocalDate.parse(end)));
    }

    private static void bad(String start, String end) {
        ApiException e = assertThrows(ApiException.class,
                () -> SettlementService.validateTerms(LocalDate.parse(start), LocalDate.parse(end)));
        assertEquals(HttpStatus.BAD_REQUEST, e.getStatus());
    }

    @Test
    void normalAcademicYearIsAccepted() {
        ok("2026-09-01", "2027-06-30");
    }

    @Test
    void sameDayIsAccepted() {
        ok("2026-09-01", "2026-09-01");
    }

    @Test
    void boundariesAreInclusive() {
        ok("2000-01-01", "2100-12-31");
    }

    @Test
    void endBeforeStartIsRejected() {
        bad("2027-06-30", "2026-09-01");
    }

    @Test
    void yearsOutsideRangeAreRejected() {
        bad("1999-12-31", "2026-06-30");
        bad("2026-09-01", "2101-01-01");
        bad("+111111-12-01", "+275760-02-01");
    }
}
