package com.freshbulk.reporting.service;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;

/**
 * Builds branded Apache POI XLSX workbooks with frozen header rows, auto-filters,
 * numeric currency/quantity cells, and spreadsheet formula-injection protection.
 */
@Service
public class ExcelReportService {

    public byte[] exportToExcel(
            String sheetTitle,
            String subtitle,
            List<String> headers,
            List<List<Object>> rows,
            String disclaimer
    ) {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            String safeSheet = sheetTitle.replaceAll("[\\\\/?*\\[\\]:]", " ");
            if (safeSheet.length() > 28) safeSheet = safeSheet.substring(0, 28);
            Sheet sheet = workbook.createSheet(safeSheet.isBlank() ? "Report" : safeSheet);

            Font titleFont = workbook.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 13);
            titleFont.setColor(IndexedColors.DARK_GREEN.getIndex());

            CellStyle titleStyle = workbook.createCellStyle();
            titleStyle.setFont(titleFont);

            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());

            CellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.DARK_GREEN.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setBorderBottom(BorderStyle.THIN);

            CellStyle numberStyle = workbook.createCellStyle();
            numberStyle.setDataFormat(workbook.createDataFormat().getFormat("#,##0.00"));

            Row r0 = sheet.createRow(0);
            Cell c0 = r0.createCell(0);
            c0.setCellValue("Arun Wholesale Mandi (FreshBulk) - " + sheetTitle);
            c0.setCellStyle(titleStyle);

            Row r1 = sheet.createRow(1);
            r1.createCell(0).setCellValue(subtitle != null ? subtitle : "");

            int headerRowIdx = 3;
            Row headerRow = sheet.createRow(headerRowIdx);
            for (int col = 0; col < headers.size(); col++) {
                Cell cell = headerRow.createCell(col);
                cell.setCellValue(sanitizeFormulaText(headers.get(col)));
                cell.setCellStyle(headerStyle);
            }

            int rowIdx = headerRowIdx + 1;
            for (List<Object> dataRow : rows) {
                Row row = sheet.createRow(rowIdx++);
                for (int col = 0; col < headers.size(); col++) {
                    Object val = col < dataRow.size() ? dataRow.get(col) : "";
                    Cell cell = row.createCell(col);
                    if (val instanceof Number num) {
                        cell.setCellValue(num.doubleValue());
                        if (val instanceof BigDecimal || val instanceof Double || val instanceof Float) {
                            cell.setCellStyle(numberStyle);
                        }
                    } else {
                        cell.setCellValue(sanitizeFormulaText(val != null ? String.valueOf(val) : ""));
                    }
                }
            }

            if (disclaimer != null && !disclaimer.isBlank()) {
                Row foot = sheet.createRow(rowIdx + 1);
                foot.createCell(0).setCellValue(sanitizeFormulaText(disclaimer));
            }

            sheet.createFreezePane(0, headerRowIdx + 1);
            if (!headers.isEmpty()) {
                sheet.setAutoFilter(new CellRangeAddress(headerRowIdx, Math.max(headerRowIdx, rowIdx - 1), 0, headers.size() - 1));
                for (int col = 0; col < headers.size(); col++) {
                    sheet.setColumnWidth(col, 22 * 256);
                }
            }

            workbook.write(baos);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to generate Excel workbook: " + e.getMessage(), e);
        }
    }

    private String sanitizeFormulaText(String text) {
        if (text == null || text.isEmpty()) return "";
        char c = text.charAt(0);
        if (c == '=' || c == '+' || c == '-' || c == '@' || c == '\t' || c == '\r') {
            return "'" + text;
        }
        return text;
    }
}
