package ua.kpi.dormitory.common;

import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import jakarta.validation.ConstraintViolation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import java.time.temporal.Temporal;
import java.util.stream.Collectors;

/**
 * Перетворює винятки на відповіді з кодом і зрозумілим текстом.
 * Помилки клієнта (некоректний JSON, дата, enum, параметр) — 400, а не 500 (D-19).
 */
@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> handleApi(ApiException ex) {
        return ResponseEntity.status(ex.getStatus()).body(new ErrorResponse(ex.getCode(), ex.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(GlobalExceptionHandler::describe)
                .distinct()
                .collect(Collectors.joining("; "));
        return badRequest(message);
    }

    /**
     * Якщо в DTO задано власне повідомлення (message = "..."), показуємо лише його — воно вже написане для людини (D-15).
     * Для стандартних повідомлень ({jakarta.validation...}) додаємо назву поля, щоб було зрозуміло, про що йдеться.
     */
    private static String describe(FieldError error) {
        boolean custom = false;
        try {
            ConstraintViolation<?> violation = error.unwrap(ConstraintViolation.class);
            String template = violation.getMessageTemplate();
            custom = template != null && !template.startsWith("{");
        } catch (IllegalArgumentException ignored) {
            // помилка не з Bean Validation (наприклад, конвертація типу) — лишаємо формат «поле: текст»
        }
        return custom ? error.getDefaultMessage() : error.getField() + ": " + error.getDefaultMessage();
    }

    /** Тіло запиту не вдалося прочитати: зламаний JSON, дата з 6-значним роком, невідоме значення enum. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadable(HttpMessageNotReadableException ex) {
        if (ex.getCause() instanceof InvalidFormatException invalid) {
            Class<?> target = invalid.getTargetType();
            String field = invalid.getPath().isEmpty() ? null : invalid.getPath().get(invalid.getPath().size() - 1).getFieldName();
            String suffix = field == null ? "" : " (поле " + field + ")";
            if (target != null && Temporal.class.isAssignableFrom(target)) {
                return badRequest("Некоректна дата" + suffix + ": очікується формат РРРР-ММ-ДД з роком від 2000 до 2100");
            }
            if (target != null && target.isEnum()) {
                return badRequest("Недопустиме значення" + suffix);
            }
            if (target != null && Number.class.isAssignableFrom(target)) {
                return badRequest("Очікується число" + suffix);
            }
        }
        return badRequest("Некоректний формат даних запиту");
    }

    /** Параметр адреси має не той тип: ?status=FOO, ?dormitoryId=abc. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return badRequest("Некоректне значення параметра " + ex.getName());
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingParam(MissingServletRequestParameterException ex) {
        return badRequest("Не вказано обов'язковий параметр " + ex.getParameterName());
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ErrorResponse> handleMissingPart(MissingServletRequestPartException ex) {
        return badRequest("Не додано файл " + ex.getRequestPartName());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> handleTooLarge(MaxUploadSizeExceededException ex) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(new ErrorResponse("PAYLOAD_TOO_LARGE", "Файл завеликий"));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleDenied(AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(new ErrorResponse("FORBIDDEN", "Недостатньо прав"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleOther(Exception ex) {
        log.error("Unexpected error", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse("INTERNAL_ERROR", "Внутрішня помилка сервера"));
    }

    private static ResponseEntity<ErrorResponse> badRequest(String message) {
        return ResponseEntity.badRequest().body(new ErrorResponse("BAD_REQUEST", message));
    }
}
