package com.freshbulk.reporting.service;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.util.List;

/**
 * Generates branded A4 green-and-white wholesale BI PDF documents using Apache PDFBox 3.
 */
@Service
public class PdfReportService {

    private static final Color BRAND_GREEN = new Color(22, 101, 52);
    private static final Color TEXT_DARK = new Color(31, 41, 55);
    private static final Color TEXT_MUTED = new Color(107, 114, 128);

    public byte[] exportToPdf(
            String reportTitle,
            String subtitle,
            List<String> headers,
            List<List<Object>> rows,
            String disclaimer
    ) {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            PDType1Font boldFont = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            PDType1Font regularFont = new PDType1Font(Standard14Fonts.FontName.HELVETICA);

            int rowsPerPage = 28;
            int totalPages = Math.max(1, (int) Math.ceil((double) Math.max(1, rows.size()) / rowsPerPage));

            for (int pageNum = 0; pageNum < totalPages; pageNum++) {
                PDPage page = new PDPage(PDRectangle.A4);
                doc.addPage(page);

                try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                    float margin = 36f;
                    float y = page.getMediaBox().getHeight() - 44f;

                    cs.setNonStrokingColor(BRAND_GREEN);
                    cs.addRect(margin, y - 8f, page.getMediaBox().getWidth() - 2 * margin, 32f);
                    cs.fill();

                    cs.beginText();
                    cs.setNonStrokingColor(Color.WHITE);
                    cs.setFont(boldFont, 12);
                    cs.newLineAtOffset(margin + 10f, y + 3f);
                    cs.showText(cleanPdfText("Arun Wholesale Mandi (FreshBulk) - " + reportTitle));
                    cs.endText();

                    y -= 28f;
                    cs.beginText();
                    cs.setNonStrokingColor(TEXT_MUTED);
                    cs.setFont(regularFont, 8.5f);
                    cs.newLineAtOffset(margin, y);
                    cs.showText(cleanPdfText((subtitle != null ? subtitle : "") + "  |  Generated: " + Instant.now() + "  |  Page " + (pageNum + 1) + "/" + totalPages));
                    cs.endText();

                    y -= 20f;
                    float colWidth = (page.getMediaBox().getWidth() - 2 * margin) / Math.max(1, headers.size());

                    cs.setNonStrokingColor(BRAND_GREEN);
                    cs.setFont(boldFont, 8f);
                    for (int col = 0; col < headers.size(); col++) {
                        cs.beginText();
                        cs.newLineAtOffset(margin + col * colWidth, y);
                        cs.showText(truncate(cleanPdfText(headers.get(col)), 22));
                        cs.endText();
                    }
                    y -= 14f;

                    int start = pageNum * rowsPerPage;
                    int end = Math.min(rows.size(), start + rowsPerPage);
                    cs.setNonStrokingColor(TEXT_DARK);
                    cs.setFont(regularFont, 8f);

                    for (int i = start; i < end; i++) {
                        List<Object> row = rows.get(i);
                        for (int col = 0; col < headers.size(); col++) {
                            String txt = col < row.size() && row.get(col) != null ? String.valueOf(row.get(col)) : "";
                            cs.beginText();
                            cs.newLineAtOffset(margin + col * colWidth, y);
                            cs.showText(truncate(cleanPdfText(txt), 24));
                            cs.endText();
                        }
                        y -= 15f;
                    }

                    if (pageNum == totalPages - 1 && disclaimer != null && !disclaimer.isBlank()) {
                        cs.beginText();
                        cs.setNonStrokingColor(TEXT_MUTED);
                        cs.setFont(regularFont, 7.5f);
                        cs.newLineAtOffset(margin, 32f);
                        cs.showText(cleanPdfText(disclaimer));
                        cs.endText();
                    }
                }
            }

            doc.save(baos);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to render PDF report: " + e.getMessage(), e);
        }
    }

    private String cleanPdfText(String s) {
        if (s == null) return "";
        return s.replaceAll("[^\\x20-\\x7E]", " ");
    }

    private String truncate(String s, int max) {
        if (s.length() <= max) return s;
        return s.substring(0, Math.max(0, max - 2)) + "..";
    }
}
