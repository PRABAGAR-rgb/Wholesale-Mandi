package com.freshbulk.reporting.service;

import com.freshbulk.util.CsvSanitizer;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Generates UTF-8 formula-injection-safe CSV documents via CsvSanitizer.
 */
@Service
public class CsvReportService {

    public byte[] exportToCsv(String title, List<String> headers, List<List<Object>> rows, String footerNote) {
        StringBuilder sb = new StringBuilder();
        sb.append(CsvSanitizer.escapeCsvCell(title)).append('\n');
        sb.append(String.join(",", headers.stream().map(CsvSanitizer::escapeCsvCell).toList())).append('\n');
        for (List<Object> row : rows) {
            sb.append(String.join(",", row.stream().map(CsvSanitizer::escapeCsvCell).toList())).append('\n');
        }
        if (footerNote != null && !footerNote.isBlank()) {
            sb.append('\n').append(CsvSanitizer.escapeCsvCell(footerNote)).append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }
}
