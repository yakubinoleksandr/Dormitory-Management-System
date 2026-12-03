package ua.kpi.dormitory.report;

import java.util.List;

/**
 * Формато-незалежний опис таблиці звіту.
 * @param summary підсумкові рядки, які друкуються під заголовком перед таблицею (може бути порожнім)
 */
public record ReportTable(String title, List<String> summary, List<String> headers, List<List<String>> rows) {
    public ReportTable {
        summary = summary == null ? List.of() : List.copyOf(summary);
    }

    public ReportTable(String title, List<String> headers, List<List<String>> rows) {
        this(title, List.of(), headers, rows);
    }
}
