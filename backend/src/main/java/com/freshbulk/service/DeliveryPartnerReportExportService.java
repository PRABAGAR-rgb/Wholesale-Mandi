package com.freshbulk.service;

import com.freshbulk.dto.delivery.DeliveryPartnerReportDtos.DeliveryPartnerReportResponseDto;
import com.freshbulk.dto.delivery.DeliveryPartnerReportDtos.DeliveryPartnerReportSummaryDto;
import com.freshbulk.dto.delivery.DeliveryPartnerReportDtos.DeliveryReportOrderItemDto;
import com.freshbulk.dto.delivery.DeliveryPartnerReportDtos.DeliveryReportSettlementDto;
import com.freshbulk.util.CsvSanitizer;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.ClientAnchor;
import org.apache.poi.ss.usermodel.CreationHelper;
import org.apache.poi.ss.usermodel.Drawing;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Generates branded Arun Wholesale Mandi (FreshBulk) PDF, Excel (.xlsx), and CSV
 * delivery partner reports with embedded logo, individual order details, COD settlement
 * handover evidence, and BigDecimal financial reconciliation summary.
 */
@Service
public class DeliveryPartnerReportExportService {

    private static final Color BRAND_GREEN = new Color(22, 101, 52);       // #166534
    private static final Color BRAND_SECONDARY = new Color(34, 197, 94);   // #22C55E
    private static final Color BRAND_MINT = new Color(240, 253, 244);      // #F0FDF4
    private static final Color ROW_ALT = new Color(248, 250, 249);         // #F8FAF9
    private static final Color BORDER_GRAY = new Color(229, 231, 235);     // #E5E7EB
    private static final Color TEXT_DARK = new Color(31, 41, 55);          // #1F2937
    private static final Color TEXT_MUTED = new Color(107, 114, 128);      // #6B7280

    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd-MMM-yyyy");

    private volatile BufferedImage cachedLogoImage;
    private volatile byte[] cachedLogoPng;

    public byte[] exportPdf(DeliveryPartnerReportResponseDto report) {
        PDRectangle landscape = new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth());
        ZoneId zone = ZoneId.of(report.getTimezone() != null ? report.getTimezone() : "Asia/Kolkata");

        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDImageXObject logoImg = LosslessFactory.createFromImage(doc, getLogoImage());

            List<PDPage> pages = new ArrayList<>();
            PDPage page = new PDPage(landscape);
            doc.addPage(page);
            pages.add(page);

            PDPageContentStream cs = new PDPageContentStream(doc, page);
            float margin = 36f;
            float width = landscape.getWidth() - 2 * margin; // 770pt
            float y = landscape.getHeight() - 32f;

            // Header Banner
            cs.setNonStrokingColor(BRAND_GREEN);
            cs.addRect(margin, y - 50f, width, 50f);
            cs.fill();
            cs.drawImage(logoImg, margin + 10f, y - 43f, 36f, 36f);

            drawText(cs, bold, 15f, Color.WHITE, margin + 56f, y - 21f, "Arun Wholesale Mandi (FreshBulk)");
            drawText(cs, regular, 8.5f, new Color(220, 252, 231), margin + 56f, y - 36f,
                    "Fresh Vegetables. Better Prices. | Delivery Partner Order & COD Report");
            drawText(cs, bold, 10.5f, Color.WHITE, margin + width - 215f, y - 22f, "DELIVERY & COD REPORT");
            drawText(cs, regular, 8.5f, new Color(220, 252, 231), margin + width - 215f, y - 36f,
                    "Report ID: " + report.getReportId());

            y -= 62f;

            // Metadata Card
            cs.setNonStrokingColor(BRAND_MINT);
            cs.addRect(margin, y - 48f, width, 46f);
            cs.fill();
            cs.setStrokingColor(new Color(187, 247, 208));
            cs.addRect(margin, y - 48f, width, 46f);
            cs.stroke();

            drawText(cs, bold, 8.5f, TEXT_DARK, margin + 10f, y - 15f,
                    "Partner: " + report.getDeliveryPartnerName() + " (" + report.getDeliveryPartnerCode() + ", ID #" + report.getDeliveryPartnerId() + ")");
            drawText(cs, regular, 8f, TEXT_DARK, margin + 335f, y - 15f,
                    "Vehicle: " + safe(report.getVehicleInfo()));
            drawText(cs, regular, 8f, TEXT_DARK, margin + 545f, y - 15f,
                    "Generated: " + formatInstant(report.getGeneratedAt(), zone));

            drawText(cs, regular, 8f, TEXT_DARK, margin + 10f, y - 33f,
                    "Date Range: " + safe(report.getSelectedDateRangeLabel()));
            drawText(cs, regular, 8f, TEXT_MUTED, margin + 335f, y - 33f,
                    "Filters: " + safe(report.getAppliedFiltersSummary()));

            y -= 64f;

            // Order table column layout summing strictly to 770pt
            float[] colWidths = {74f, 56f, 74f, 90f, 64f, 52f, 46f, 50f, 48f, 48f, 64f, 104f};
            String[] headers = {
                    "Order ID / #", "Order Date", "Customer", "Products", "Quantities",
                    "Order Amt", "Pay Mode", "COD Coll.", "Settled", "Pending", "Status", "Delivered / Settle Ref"
            };

            drawPdfOrderTableHeader(cs, bold, margin, width, y, colWidths, headers);
            y -= 20f;

            if (report.getOrders().isEmpty()) {
                drawText(cs, regular, 9f, TEXT_MUTED, margin + 8f, y - 4f,
                        "No delivery assignments matched the selected date range and filter criteria.");
                y -= 24f;
            } else {
                for (int idx = 0; idx < report.getOrders().size(); idx++) {
                    DeliveryReportOrderItemDto row = report.getOrders().get(idx);

                    List<String> orderLines = List.of(safe(row.getOrderNumber()), "ID: #" + row.getOrderId());
                    List<String> dateLines = List.of(formatInstantDateOnly(row.getOrderDate(), zone), formatInstantTimeOnly(row.getOrderDate(), zone));
                    List<String> custLines = wrapText(safe(row.getCustomerName()), 14, 2);
                    List<String> prodLines = wrapText(safe(row.getProductNames()), 18, 2);
                    List<String> qtyLines = wrapText(safe(row.getQuantitiesSummary()), 13, 2);
                    List<String> amtLines = List.of(formatMoney(row.getOrderAmount()));
                    List<String> payLines = List.of(shortPayment(row.getPaymentMethod()));
                    List<String> codLines = List.of(row.isCodOrder() ? formatMoney(row.getCollectedCodAmount()) : "Online/NA");
                    List<String> setLines = List.of(row.isCodOrder() ? formatMoney(row.getSettledAmount()) : "NA");
                    List<String> penLines = List.of(row.isCodOrder() ? formatMoney(row.getPendingSettlementAmount()) : "NA");
                    List<String> stLines = wrapText(safe(row.getDeliveryStatus()), 12, 2);
                    String refPart = row.getSettlementReference() != null
                            ? row.getSettlementReference()
                            : (row.isCodOrder() ? safe(row.getCodSettlementStatus()) : "Non-COD");
                    List<String> delLines = List.of(
                            row.getDeliveryCompletionDate() != null ? formatInstantDateOnly(row.getDeliveryCompletionDate(), zone) : "Pending/Closed",
                            truncate(refPart, 26)
                    );

                    List<List<String>> cells = List.of(
                            orderLines, dateLines, custLines, prodLines, qtyLines,
                            amtLines, payLines, codLines, setLines, penLines, stLines, delLines
                    );
                    int maxLines = cells.stream().mapToInt(List::size).max().orElse(1);
                    float rowHeight = Math.max(22f, maxLines * 10.5f + 6f);

                    if (y - rowHeight < 64f) {
                        cs.close();
                        page = new PDPage(landscape);
                        doc.addPage(page);
                        pages.add(page);
                        cs = new PDPageContentStream(doc, page);
                        y = landscape.getHeight() - 36f;
                        drawText(cs, bold, 9.5f, BRAND_GREEN, margin, y,
                                "Arun Wholesale Mandi (FreshBulk) - Report " + report.getReportId() + " (" + report.getDeliveryPartnerName() + ")");
                        y -= 16f;
                        drawPdfOrderTableHeader(cs, bold, margin, width, y, colWidths, headers);
                        y -= 20f;
                    }

                    if (idx % 2 == 1) {
                        cs.setNonStrokingColor(ROW_ALT);
                        cs.addRect(margin, y - rowHeight + 4f, width, rowHeight);
                        cs.fill();
                    }
                    cs.setStrokingColor(BORDER_GRAY);
                    cs.moveTo(margin, y - rowHeight + 4f);
                    cs.lineTo(margin + width, y - rowHeight + 4f);
                    cs.stroke();

                    float x = margin;
                    for (int c = 0; c < cells.size(); c++) {
                        List<String> lines = cells.get(c);
                        for (int l = 0; l < lines.size(); l++) {
                            drawText(cs, c == 0 ? bold : regular, 7.2f, c == 0 ? BRAND_GREEN : TEXT_DARK,
                                    x + 3f, y - 6f - (l * 10f), lines.get(l));
                        }
                        x += colWidths[c];
                    }
                    y -= rowHeight;
                }
            }

            // COD Settlement History section (evidence of cash handover)
            if (y < 140f) {
                cs.close();
                page = new PDPage(landscape);
                doc.addPage(page);
                pages.add(page);
                cs = new PDPageContentStream(doc, page);
                y = landscape.getHeight() - 40f;
            } else {
                y -= 14f;
            }

            drawText(cs, bold, 10f, BRAND_GREEN, margin, y, "COD Settlement History (Verified Cash Handover Evidence)");
            y -= 14f;
            if (report.getSettlements().isEmpty()) {
                drawText(cs, regular, 8f, TEXT_MUTED, margin, y, "No COD batch settlements recorded in this period.");
                y -= 16f;
            } else {
                float[] sWidths = {125f, 68f, 52f, 82f, 72f, 72f, 64f, 85f, 150f};
                String[] sHeaders = {"Settlement Ref", "Date", "Method", "External Ref", "Collected", "Settled", "Status", "Verified By", "Orders / Notes"};
                drawPdfOrderTableHeader(cs, bold, margin, width, y, sWidths, sHeaders);
                y -= 18f;
                for (DeliveryReportSettlementDto s : report.getSettlements()) {
                    if (y < 70f) {
                        cs.close();
                        page = new PDPage(landscape);
                        doc.addPage(page);
                        pages.add(page);
                        cs = new PDPageContentStream(doc, page);
                        y = landscape.getHeight() - 40f;
                        drawPdfOrderTableHeader(cs, bold, margin, width, y, sWidths, sHeaders);
                        y -= 18f;
                    }
                    String ordersOrNote = String.join(", ", s.getOrderNumbers());
                    if (s.getReversalReason() != null) {
                        ordersOrNote += " [Reversed: " + s.getReversalReason() + "]";
                    }
                    String[] vals = {
                            safe(s.getSettlementReference()),
                            s.getSettlementDate() != null ? s.getSettlementDate().format(DATE_FMT) : "-",
                            safe(s.getSettlementMethod()),
                            safe(s.getSettlementReferenceExternal(), "-"),
                            formatMoney(s.getTotalCollectedAmount()),
                            formatMoney(s.getSettledAmount()),
                            safe(s.getStatus()),
                            safe(s.getVerifiedByName(), "Admin"),
                            truncate(ordersOrNote, 36)
                    };
                    float sx = margin;
                    for (int c = 0; c < vals.length; c++) {
                        int maxLen = (c == 0) ? 28 : (c == 8 ? 36 : 20);
                        drawText(cs, c == 0 ? bold : regular, 7.2f, TEXT_DARK, sx + 3f, y - 4f, truncate(vals[c], maxLen));
                        sx += sWidths[c];
                    }
                    y -= 15f;
                }
            }

            // Financial Summary at the bottom
            if (y < 135f) {
                cs.close();
                page = new PDPage(landscape);
                doc.addPage(page);
                pages.add(page);
                cs = new PDPageContentStream(doc, page);
                y = landscape.getHeight() - 45f;
            } else {
                y -= 12f;
            }

            DeliveryPartnerReportSummaryDto sum = report.getSummary();
            cs.setNonStrokingColor(BRAND_MINT);
            cs.addRect(margin, y - 92f, width, 92f);
            cs.fill();
            cs.setStrokingColor(BRAND_GREEN);
            cs.addRect(margin, y - 92f, width, 92f);
            cs.stroke();

            drawText(cs, bold, 10f, BRAND_GREEN, margin + 12f, y - 16f,
                    "Financial Summary & Cash Accountability (Amounts in INR; Online-Paid & Credit Orders Separated from COD)");
            drawText(cs, bold, 8.5f, TEXT_DARK, margin + 12f, y - 34f,
                    "Total Orders: " + sum.getTotalOrders()
                            + "   |   Delivered: " + sum.getDeliveredOrders()
                            + "   |   Cancelled: " + sum.getCancelledOrders()
                            + "   |   Total Order Value: INR " + formatMoney(sum.getTotalOrderValue()));
            drawText(cs, regular, 8.5f, TEXT_DARK, margin + 12f, y - 51f,
                    "Online-Paid Orders (" + sum.getOnlinePaidOrderCount() + "): INR " + formatMoney(sum.getOnlinePaidOrderValue())
                            + "   |   Credit Orders (" + sum.getCreditOrderCount() + "): INR " + formatMoney(sum.getCreditOrderValue())
                            + "   |   COD Orders (" + sum.getCodOrderCount() + "): INR " + formatMoney(sum.getCodOrderValue()));
            drawText(cs, bold, 9f, BRAND_GREEN, margin + 12f, y - 70f,
                    "Total COD Collected: INR " + formatMoney(sum.getTotalCodCollected())
                            + "     |     Total Settled Amount: INR " + formatMoney(sum.getTotalSettledAmount())
                            + "     |     Pending Settlement Amount: INR " + formatMoney(sum.getPendingSettlementAmount()));
            drawText(cs, regular, 7.5f, TEXT_MUTED, margin + 12f, y - 84f,
                    "Audit Note: Read-only export from verified MySQL transaction records. Excludes sensitive customer PII, KYC documents & payment credentials.");

            cs.close();

            for (int p = 0; p < pages.size(); p++) {
                try (PDPageContentStream footer = new PDPageContentStream(doc, pages.get(p), PDPageContentStream.AppendMode.APPEND, true)) {
                    drawText(footer, regular, 7.5f, TEXT_MUTED, margin, 22f,
                            "Arun Wholesale Mandi (FreshBulk) | Report " + report.getReportId()
                                    + " | Partner: " + report.getDeliveryPartnerName()
                                    + " | Page " + (p + 1) + " of " + pages.size());
                }
            }

            doc.save(baos);
            return baos.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to export delivery report PDF: " + ex.getMessage(), ex);
        }
    }

    public byte[] exportExcel(DeliveryPartnerReportResponseDto report) {
        ZoneId zone = ZoneId.of(report.getTimezone() != null ? report.getTimezone() : "Asia/Kolkata");
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Delivery Orders Report");

            Font titleFont = wb.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 14);
            titleFont.setColor(IndexedColors.DARK_GREEN.getIndex());
            CellStyle titleStyle = wb.createCellStyle();
            titleStyle.setFont(titleFont);

            Font boldFont = wb.createFont();
            boldFont.setBold(true);
            CellStyle boldStyle = wb.createCellStyle();
            boldStyle.setFont(boldFont);

            Font headerFont = wb.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            CellStyle headerStyle = wb.createCellStyle();
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.DARK_GREEN.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setBorderBottom(BorderStyle.THIN);

            CellStyle moneyStyle = wb.createCellStyle();
            moneyStyle.setDataFormat(wb.createDataFormat().getFormat("#,##0.00"));
            moneyStyle.setAlignment(HorizontalAlignment.RIGHT);

            CellStyle summaryMoneyStyle = wb.createCellStyle();
            summaryMoneyStyle.cloneStyleFrom(moneyStyle);
            summaryMoneyStyle.setFont(boldFont);

            // Embed Business Logo
            int pictureIdx = wb.addPicture(getLogoPngBytes(), Workbook.PICTURE_TYPE_PNG);
            CreationHelper helper = wb.getCreationHelper();
            Drawing<?> drawing = sheet.createDrawingPatriarch();
            ClientAnchor anchor = helper.createClientAnchor();
            anchor.setCol1(0);
            anchor.setRow1(0);
            anchor.setCol2(1);
            anchor.setRow2(3);
            drawing.createPicture(anchor, pictureIdx);

            Row r0 = sheet.createRow(0);
            Cell titleCell = r0.createCell(1);
            titleCell.setCellValue("Arun Wholesale Mandi (FreshBulk) - Delivery Partner Orders & COD Report");
            titleCell.setCellStyle(titleStyle);

            Row r1 = sheet.createRow(1);
            r1.createCell(1).setCellValue(safeCell("Report ID: " + report.getReportId()
                    + " | Partner: " + report.getDeliveryPartnerName()
                    + " (" + report.getDeliveryPartnerCode() + ", ID #" + report.getDeliveryPartnerId() + ")"));

            Row r2 = sheet.createRow(2);
            r2.createCell(1).setCellValue(safeCell("Date Range: " + report.getSelectedDateRangeLabel()
                    + " | " + report.getAppliedFiltersSummary()
                    + " | Generated: " + formatInstant(report.getGeneratedAt(), zone)));

            int headerRowIdx = 4;
            List<String> headers = List.of(
                    "Order Number", "Order ID", "Order Date", "Customer Name", "Product Names", "Quantities",
                    "Order Amount (INR)", "Payment Method", "Collected COD (INR)", "Settled Amount (INR)",
                    "Pending Settlement (INR)", "COD Status", "Settlement Ref", "Settlement Date",
                    "Delivery Status", "Delivery Completion Date"
            );
            Row hr = sheet.createRow(headerRowIdx);
            for (int c = 0; c < headers.size(); c++) {
                Cell cell = hr.createCell(c);
                cell.setCellValue(headers.get(c));
                cell.setCellStyle(headerStyle);
            }

            int rowIdx = headerRowIdx + 1;
            for (DeliveryReportOrderItemDto item : report.getOrders()) {
                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(safeCell(item.getOrderNumber()));
                row.createCell(1).setCellValue(item.getOrderId());
                row.createCell(2).setCellValue(formatInstant(item.getOrderDate(), zone));
                row.createCell(3).setCellValue(safeCell(item.getCustomerName()));
                row.createCell(4).setCellValue(safeCell(item.getProductNames()));
                row.createCell(5).setCellValue(safeCell(item.getQuantitiesSummary()));

                setMoneyCell(row.createCell(6), item.getOrderAmount(), moneyStyle);
                row.createCell(7).setCellValue(safeCell(item.getPaymentMethod()));
                setMoneyCell(row.createCell(8), item.getCollectedCodAmount(), moneyStyle);
                setMoneyCell(row.createCell(9), item.getSettledAmount(), moneyStyle);
                setMoneyCell(row.createCell(10), item.getPendingSettlementAmount(), moneyStyle);

                row.createCell(11).setCellValue(safeCell(item.getCodSettlementStatus()));
                row.createCell(12).setCellValue(safeCell(item.getSettlementReference() != null ? item.getSettlementReference() : "-"));
                row.createCell(13).setCellValue(item.getSettlementDate() != null ? item.getSettlementDate().toString() : "-");
                row.createCell(14).setCellValue(safeCell(item.getDeliveryStatus()));
                row.createCell(15).setCellValue(item.getDeliveryCompletionDate() != null ? formatInstant(item.getDeliveryCompletionDate(), zone) : "-");
            }

            sheet.createFreezePane(0, headerRowIdx + 1);
            sheet.setAutoFilter(new CellRangeAddress(headerRowIdx, Math.max(headerRowIdx, rowIdx - 1), 0, headers.size() - 1));

            // Financial Summary at the bottom of sheet 1
            rowIdx += 1;
            DeliveryPartnerReportSummaryDto sum = report.getSummary();
            Row sHead = sheet.createRow(rowIdx++);
            Cell shCell = sHead.createCell(0);
            shCell.setCellValue("FINANCIAL SUMMARY & CASH RECONCILIATION");
            shCell.setCellStyle(titleStyle);

            addExcelSummaryRow(sheet, rowIdx++, "Total Assigned Orders", BigDecimal.valueOf(sum.getTotalOrders()), boldStyle, null);
            addExcelSummaryRow(sheet, rowIdx++, "Delivered Orders", BigDecimal.valueOf(sum.getDeliveredOrders()), boldStyle, null);
            addExcelSummaryRow(sheet, rowIdx++, "Cancelled Orders", BigDecimal.valueOf(sum.getCancelledOrders()), boldStyle, null);
            addExcelSummaryRow(sheet, rowIdx++, "Total Order Value (INR)", sum.getTotalOrderValue(), boldStyle, summaryMoneyStyle);
            addExcelSummaryRow(sheet, rowIdx++, "Online-Paid Orders Value (INR - Excluded from COD Cash)", sum.getOnlinePaidOrderValue(), boldStyle, summaryMoneyStyle);
            addExcelSummaryRow(sheet, rowIdx++, "Credit Orders Value (INR - Excluded from COD Cash)", sum.getCreditOrderValue(), boldStyle, summaryMoneyStyle);
            addExcelSummaryRow(sheet, rowIdx++, "Total COD Collected (INR)", sum.getTotalCodCollected(), boldStyle, summaryMoneyStyle);
            addExcelSummaryRow(sheet, rowIdx++, "Total Settled Amount (INR)", sum.getTotalSettledAmount(), boldStyle, summaryMoneyStyle);
            addExcelSummaryRow(sheet, rowIdx++, "Pending Settlement Amount (INR)", sum.getPendingSettlementAmount(), boldStyle, summaryMoneyStyle);

            for (int c = 0; c < headers.size(); c++) {
                sheet.setColumnWidth(c, c == 4 || c == 5 ? 32 * 256 : 20 * 256);
            }

            // Sheet 2: COD Settlement History
            Sheet setSheet = wb.createSheet("COD Settlement History");
            Row sr0 = setSheet.createRow(0);
            Cell sc0 = sr0.createCell(0);
            sc0.setCellValue("Arun Wholesale Mandi - COD Settlement Handover History (" + report.getDeliveryPartnerName() + ")");
            sc0.setCellStyle(titleStyle);

            List<String> sHeaders = List.of(
                    "Settlement Reference", "Settlement Date", "Method", "External Reference",
                    "Collected (INR)", "Settled (INR)", "Status", "Verified By", "Linked Orders", "Notes / Reversal Reason"
            );
            Row shr = setSheet.createRow(2);
            for (int c = 0; c < sHeaders.size(); c++) {
                Cell cell = shr.createCell(c);
                cell.setCellValue(sHeaders.get(c));
                cell.setCellStyle(headerStyle);
            }
            int sRowIdx = 3;
            for (DeliveryReportSettlementDto s : report.getSettlements()) {
                Row sr = setSheet.createRow(sRowIdx++);
                sr.createCell(0).setCellValue(safeCell(s.getSettlementReference()));
                sr.createCell(1).setCellValue(s.getSettlementDate() != null ? s.getSettlementDate().toString() : "-");
                sr.createCell(2).setCellValue(safeCell(s.getSettlementMethod()));
                sr.createCell(3).setCellValue(safeCell(s.getSettlementReferenceExternal() != null ? s.getSettlementReferenceExternal() : "-"));
                setMoneyCell(sr.createCell(4), s.getTotalCollectedAmount(), moneyStyle);
                setMoneyCell(sr.createCell(5), s.getSettledAmount(), moneyStyle);
                sr.createCell(6).setCellValue(safeCell(s.getStatus()));
                sr.createCell(7).setCellValue(safeCell(s.getVerifiedByName()));
                sr.createCell(8).setCellValue(safeCell(String.join(", ", s.getOrderNumbers())));
                String note = s.getReversalReason() != null ? "Reversed: " + s.getReversalReason() : safe(s.getNotes(), "-");
                sr.createCell(9).setCellValue(safeCell(note));
            }
            for (int c = 0; c < sHeaders.size(); c++) {
                setSheet.setColumnWidth(c, 22 * 256);
            }

            wb.write(baos);
            return baos.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to export delivery report Excel: " + ex.getMessage(), ex);
        }
    }

    public byte[] exportCsv(DeliveryPartnerReportResponseDto report) {
        ZoneId zone = ZoneId.of(report.getTimezone() != null ? report.getTimezone() : "Asia/Kolkata");
        StringBuilder sb = new StringBuilder();

        appendCsvRow(sb, List.of("Business Name", "Arun Wholesale Mandi (FreshBulk)", "Logo Ref", "FreshBulk Official Emblem"));
        appendCsvRow(sb, List.of("Report ID", report.getReportId(), "Generated At", formatInstant(report.getGeneratedAt(), zone)));
        appendCsvRow(sb, List.of("Delivery Partner", report.getDeliveryPartnerName(), "Partner ID", report.getDeliveryPartnerCode() + " (#" + report.getDeliveryPartnerId() + ")"));
        appendCsvRow(sb, List.of("Date Range", report.getSelectedDateRangeLabel(), "Filters", report.getAppliedFiltersSummary()));
        sb.append('\n');

        appendCsvRow(sb, List.of(
                "Order Number", "Order ID", "Order Date", "Customer Name", "Product Names", "Quantities",
                "Order Amount (INR)", "Payment Method", "Collected COD Amount (INR)", "Settled Amount (INR)",
                "Pending Settlement Amount (INR)", "COD Settlement Status", "Settlement Reference", "Settlement Date",
                "Delivery Status", "Delivery Completion Date"
        ));

        for (DeliveryReportOrderItemDto item : report.getOrders()) {
            appendCsvRow(sb, List.of(
                    item.getOrderNumber(),
                    item.getOrderId(),
                    formatInstant(item.getOrderDate(), zone),
                    item.getCustomerName(),
                    item.getProductNames(),
                    item.getQuantitiesSummary(),
                    formatMoney(item.getOrderAmount()),
                    item.getPaymentMethod(),
                    formatMoney(item.getCollectedCodAmount()),
                    formatMoney(item.getSettledAmount()),
                    formatMoney(item.getPendingSettlementAmount()),
                    item.getCodSettlementStatus(),
                    item.getSettlementReference() != null ? item.getSettlementReference() : "-",
                    item.getSettlementDate() != null ? item.getSettlementDate().toString() : "-",
                    item.getDeliveryStatus(),
                    item.getDeliveryCompletionDate() != null ? formatInstant(item.getDeliveryCompletionDate(), zone) : "-"
            ));
        }

        sb.append('\n');
        appendCsvRow(sb, List.of("COD SETTLEMENT HISTORY"));
        appendCsvRow(sb, List.of("Settlement Reference", "Settlement Date", "Method", "External Ref", "Collected (INR)", "Settled (INR)", "Status", "Verified By", "Linked Orders", "Notes / Reversal Reason"));
        for (DeliveryReportSettlementDto s : report.getSettlements()) {
            String note = s.getReversalReason() != null ? "Reversed: " + s.getReversalReason() : safe(s.getNotes(), "-");
            appendCsvRow(sb, List.of(
                    s.getSettlementReference(),
                    s.getSettlementDate() != null ? s.getSettlementDate().toString() : "-",
                    s.getSettlementMethod(),
                    s.getSettlementReferenceExternal() != null ? s.getSettlementReferenceExternal() : "-",
                    formatMoney(s.getTotalCollectedAmount()),
                    formatMoney(s.getSettledAmount()),
                    s.getStatus(),
                    s.getVerifiedByName(),
                    String.join(", ", s.getOrderNumbers()),
                    note
            ));
        }

        sb.append('\n');
        DeliveryPartnerReportSummaryDto sum = report.getSummary();
        appendCsvRow(sb, List.of("FINANCIAL SUMMARY"));
        appendCsvRow(sb, List.of("Total Orders", sum.getTotalOrders()));
        appendCsvRow(sb, List.of("Delivered Orders", sum.getDeliveredOrders()));
        appendCsvRow(sb, List.of("Cancelled Orders", sum.getCancelledOrders()));
        appendCsvRow(sb, List.of("Total Order Value (INR)", formatMoney(sum.getTotalOrderValue())));
        appendCsvRow(sb, List.of("Online-Paid Orders Count", sum.getOnlinePaidOrderCount(), "Online-Paid Value (INR)", formatMoney(sum.getOnlinePaidOrderValue())));
        appendCsvRow(sb, List.of("Credit Orders Count", sum.getCreditOrderCount(), "Credit Orders Value (INR)", formatMoney(sum.getCreditOrderValue())));
        appendCsvRow(sb, List.of("Total COD Collected (INR)", formatMoney(sum.getTotalCodCollected())));
        appendCsvRow(sb, List.of("Total Settled Amount (INR)", formatMoney(sum.getTotalSettledAmount())));
        appendCsvRow(sb, List.of("Pending Settlement Amount (INR)", formatMoney(sum.getPendingSettlementAmount())));

        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private void addExcelSummaryRow(Sheet sheet, int rowIdx, String label, BigDecimal value, CellStyle labelStyle, CellStyle moneyStyle) {
        Row r = sheet.createRow(rowIdx);
        Cell lc = r.createCell(0);
        lc.setCellValue(safeCell(label));
        lc.setCellStyle(labelStyle);
        Cell vc = r.createCell(1);
        if (moneyStyle != null) {
            setMoneyCell(vc, value, moneyStyle);
        } else {
            vc.setCellValue(value != null ? value.longValue() : 0L);
            vc.setCellStyle(labelStyle);
        }
    }

    private void setMoneyCell(Cell cell, BigDecimal val, CellStyle style) {
        cell.setCellValue(val != null ? val.doubleValue() : 0.0);
        cell.setCellStyle(style);
    }

    private void appendCsvRow(StringBuilder sb, List<?> cells) {
        sb.append(String.join(",", cells.stream().map(CsvSanitizer::escapeCsvCell).toList())).append('\n');
    }

    private void drawPdfOrderTableHeader(
            PDPageContentStream cs,
            PDType1Font bold,
            float margin,
            float width,
            float y,
            float[] colWidths,
            String[] headers
    ) throws IOException {
        cs.setNonStrokingColor(BRAND_GREEN);
        cs.addRect(margin, y - 4f, width, 18f);
        cs.fill();
        float x = margin;
        for (int i = 0; i < headers.length; i++) {
            drawText(cs, bold, 7.3f, Color.WHITE, x + 3f, y + 2f, headers[i]);
            x += colWidths[i];
        }
    }

    private void drawText(PDPageContentStream cs, PDType1Font font, float size, Color color, float x, float y, String text) throws IOException {
        cs.beginText();
        cs.setNonStrokingColor(color);
        cs.setFont(font, size);
        cs.newLineAtOffset(x, y);
        cs.showText(cleanAscii(text));
        cs.endText();
    }

    private BufferedImage getLogoImage() {
        if (cachedLogoImage != null) {
            return cachedLogoImage;
        }
        BufferedImage img = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        g.setColor(BRAND_GREEN);
        g.fill(new RoundRectangle2D.Double(0, 0, 128, 128, 32, 32));

        // Leaf shape matching frontend/public/favicon.svg
        Path2D leaf = new Path2D.Double();
        leaf.moveTo(92, 36);
        leaf.curveTo(64, 36, 40, 52, 36, 84);
        leaf.curveTo(68, 80, 88, 60, 92, 36);
        leaf.closePath();
        g.setColor(BRAND_SECONDARY);
        g.fill(leaf);

        Path2D stem = new Path2D.Double();
        stem.moveTo(36, 92);
        stem.quadTo(52, 66, 84, 44);
        g.setColor(BRAND_MINT);
        g.setStroke(new BasicStroke(6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(stem);

        g.dispose();
        cachedLogoImage = img;
        return img;
    }

    private byte[] getLogoPngBytes() throws IOException {
        if (cachedLogoPng != null) {
            return cachedLogoPng;
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(getLogoImage(), "png", out);
        cachedLogoPng = out.toByteArray();
        return cachedLogoPng;
    }

    private List<String> wrapText(String text, int maxCharsPerLine, int maxLines) {
        if (text == null || text.isBlank()) {
            return List.of("-");
        }
        String clean = cleanAscii(text);
        List<String> lines = new ArrayList<>();
        int idx = 0;
        while (idx < clean.length() && lines.size() < maxLines) {
            int end = Math.min(clean.length(), idx + maxCharsPerLine);
            if (end < clean.length() && lines.size() < maxLines - 1) {
                int space = clean.lastIndexOf(' ', end);
                if (space > idx + 3) {
                    end = space;
                }
            }
            String chunk = clean.substring(idx, end).trim();
            if (lines.size() == maxLines - 1 && end < clean.length()) {
                chunk = truncate(chunk, Math.max(4, maxCharsPerLine - 2)) + "..";
            }
            lines.add(chunk);
            idx = end;
            while (idx < clean.length() && clean.charAt(idx) == ' ') {
                idx++;
            }
        }
        return lines.isEmpty() ? List.of("-") : lines;
    }

    private String cleanAscii(String val) {
        if (val == null) return "";
        return val.replace("₹", "INR ").replaceAll("[^\\x20-\\x7E]", " ").trim();
    }

    private String safeCell(String text) {
        if (text == null || text.isEmpty()) return "";
        char c = text.charAt(0);
        if (c == '=' || c == '+' || c == '-' || c == '@' || c == '\t' || c == '\r') {
            return "'" + text;
        }
        return text;
    }

    private String safe(String val) {
        return val != null ? val : "";
    }

    private String safe(String val, String fallback) {
        return val != null && !val.isBlank() ? val : fallback;
    }

    private String truncate(String val, int max) {
        if (val == null) return "";
        return val.length() <= max ? val : val.substring(0, Math.max(0, max - 2)) + "..";
    }

    private String formatMoney(BigDecimal val) {
        return val != null ? String.format("%,.2f", val) : "0.00";
    }

    private String formatInstant(Instant instant, ZoneId zone) {
        if (instant == null) return "-";
        return TS_FMT.format(instant.atZone(zone)) + " IST";
    }

    private String formatInstantDateOnly(Instant instant, ZoneId zone) {
        if (instant == null) return "-";
        return DATE_FMT.format(instant.atZone(zone));
    }

    private String formatInstantTimeOnly(Instant instant, ZoneId zone) {
        if (instant == null) return "";
        return DateTimeFormatter.ofPattern("HH:mm").format(instant.atZone(zone));
    }

    private String shortPayment(String pm) {
        if (pm == null) return "-";
        return switch (pm) {
            case "CASH_ON_DELIVERY" -> "COD";
            case "RAZORPAY_ONLINE" -> "ONLINE";
            case "BUSINESS_CREDIT", "CREDIT" -> "CREDIT";
            default -> truncate(pm, 10);
        };
    }
}
