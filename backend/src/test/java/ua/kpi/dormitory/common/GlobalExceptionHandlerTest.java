package ua.kpi.dormitory.common;

import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/** D-19, NFR-02: помилки клієнта — 400 зі зрозумілим текстом, а не 500. */
class GlobalExceptionHandlerTest {
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    private static HttpMessageNotReadableException unreadable(Class<?> target) {
        InvalidFormatException cause = InvalidFormatException.from(null, "bad", "111111-12-01", target);
        return new HttpMessageNotReadableException("bad", cause, (HttpInputMessage) null);
    }

    enum Sample { A }

    @Test
    void badDateIs400() {
        ResponseEntity<ErrorResponse> r = handler.handleUnreadable(unreadable(LocalDate.class));
        assertEquals(HttpStatus.BAD_REQUEST, r.getStatusCode());
        assertTrue(r.getBody().message().startsWith("Некоректна дата"));
    }

    @Test
    void badEnumIs400() {
        ResponseEntity<ErrorResponse> r = handler.handleUnreadable(unreadable(Sample.class));
        assertEquals(HttpStatus.BAD_REQUEST, r.getStatusCode());
        assertTrue(r.getBody().message().startsWith("Недопустиме значення"));
    }

    @Test
    void brokenJsonIs400() {
        ResponseEntity<ErrorResponse> r = handler.handleUnreadable(
                new HttpMessageNotReadableException("broken", (HttpInputMessage) null));
        assertEquals(HttpStatus.BAD_REQUEST, r.getStatusCode());
    }

    @Test
    void apiExceptionKeepsItsStatus() {
        ResponseEntity<ErrorResponse> r = handler.handleApi(ApiException.conflict("Ліжко-місце вже зайняте"));
        assertEquals(HttpStatus.CONFLICT, r.getStatusCode());
        assertEquals("CONFLICT", r.getBody().code());
    }

    @Test
    void unexpectedErrorIs500WithoutDetails() {
        ResponseEntity<ErrorResponse> r = handler.handleOther(new IllegalStateException("SQL: secret details"));
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, r.getStatusCode());
        assertFalse(r.getBody().message().contains("SQL"));
    }
}
