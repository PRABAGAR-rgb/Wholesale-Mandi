package com.freshbulk.service;

import com.freshbulk.entity.Invoice;
import com.freshbulk.entity.InvoiceItem;
import com.freshbulk.enums.DocumentType;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Generates A4 branded green-and-white wholesale PDF documents using Apache PDFBox
 * from immutable database invoice snapshots, with multi-page table pagination.
 */
@Service
public class InvoicePdfService {

    private static final Color BRAND_GREEN = new Color(22, 101, 52);      // #166534
    private static final Color BRAND_MINT = new Color(240, 253, 244);     // #F0FDF4
    private static final Color TEXT_DARK = new Color(31, 41, 55);         // #1F2937
    private static final Color TEXT_MUTED = new Color(107, 114, 128);     // #6B7280

    @Value("${app.invoice.storage-dir:./invoices}")
    private String storageDir;

    public byte[] generateAndStoreInvoicePdf(
            Invoice invoice,
            List<InvoiceItem> items,
            String businessName,
            String businessAddress,
            String businessPhone,
            String businessEmail,
            String customerName,
            String customerBusinessName,
            String billingAddress,
            String deliveryAddress
    ) {
        byte[] pdfBytes = renderInvoicePdfBytes(
                invoice, items, businessName, businessAddress, businessPhone, businessEmail,
                customerName, customerBusinessName, billingAddress, deliveryAddress
        );
        try {
            Path dir = Path.of(storageDir).toAbsolutePath().normalize();
            Files.createDirectories(dir);
            String safeFileName = invoice.getInvoiceNumber().replaceAll("[^A-Za-z0-9._-]", "_") + ".pdf";
            Path target = dir.resolve(safeFileName);
            Files.write(target, pdfBytes);
            invoice.setPdfStoragePath(target.toString());
        } catch (IOException ignored) {
            // Byte stream download still succeeds even if local archival directory is read-only
        }
        return pdfBytes;
    }

    public byte[] renderInvoicePdfBytes(
            Invoice invoice,
            List<InvoiceItem> items,
            String businessName,
            String businessAddress,
            String businessPhone,
            String businessEmail,
            String customerName,
            String customerBusinessName,
            String billingAddress,
            String deliveryAddress
    ) {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);

            List<PDPage> pages = new ArrayList<>();
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            pages.add(page);

            PDPageContentStream cs = new PDPageContentStream(doc, page);
            float margin = 40f;
            float width = PDRectangle.A4.getWidth() - 2 * margin;
            float y = PDRectangle.A4.getHeight() - 40f;

            // Green header banner
            cs.setNonStrokingColor(BRAND_GREEN);
            cs.addRect(margin, y - 58f, width, 58f);
            cs.fill();

            cs.beginText();
            cs.setNonStrokingColor(Color.WHITE);
            cs.setFont(bold, 16);
            cs.newLineAtOffset(margin + 14f, y - 24f);
            cs.showText(sanitizeAscii(businessName));
            cs.endText();

            cs.beginText();
            cs.setFont(regular, 9);
            cs.newLineAtOffset(margin + 14f, y - 40f);
            cs.showText(sanitizeAscii("Fresh Vegetables. Better Prices. | " + safe(businessPhone) + " | " + safe(businessEmail)));
            cs.endText();

            String docHeading = formatDocumentHeading(invoice.getDocumentType());
            cs.beginText();
            cs.setFont(bold, 12);
            cs.newLineAtOffset(margin + width - 175f, y - 34f);
            cs.showText(sanitizeAscii(docHeading));
            cs.endText();

            y -= 76f;

            // Metadata + Seller GSTIN vs Buyer Box
            cs.setNonStrokingColor(BRAND_MINT);
            cs.addRect(margin, y - 78f, width, 74f);
            cs.fill();

            drawText(cs, bold, 9.5f, TEXT_DARK, margin + 10f, y - 18f,
                    "Document No: " + invoice.getInvoiceNumber() + "    Date: " + invoice.getInvoiceDate() + "    Order: " + invoice.getOrder().getOrderNumber());
            drawText(cs, regular, 8.5f, TEXT_DARK, margin + 10f, y - 33f,
                    "Seller Address: " + truncate(businessAddress, 62) + (StringUtils.hasText(invoice.getBusinessGstin()) ? " | GSTIN: " + invoice.getBusinessGstin() : " | Unregistered Supply"));
            drawText(cs, regular, 8.5f, TEXT_DARK, margin + 10f, y - 48f,
                    "Billed To: " + safe(customerBusinessName, customerName) + " (" + safe(customerName) + ")"
                            + (StringUtils.hasText(invoice.getCustomerGstin()) ? " | Buyer GSTIN: " + invoice.getCustomerGstin() : ""));
            drawText(cs, regular, 8.5f, TEXT_MUTED, margin + 10f, y - 63f,
                    "Place of Supply: " + safe(invoice.getPlaceOfSupply(), "Local") + " | Ship To: " + truncate(deliveryAddress, 55));

            y -= 94f;

            // Table header
            drawTableHeader(cs, bold, margin, width, y);
            y -= 24f;

            for (InvoiceItem item : items) {
                if (y < 140f) {
                    cs.close();
                    page = new PDPage(PDRectangle.A4);
                    doc.addPage(page);
                    pages.add(page);
                    cs = new PDPageContentStream(doc, page);
                    y = PDRectangle.A4.getHeight() - 48f;
                    drawTableHeader(cs, bold, margin, width, y);
                    y -= 24f;
                }

                drawText(cs, regular, 8.5f, TEXT_DARK, margin + 6f, y, truncate(item.getProductName(), 28));
                drawText(cs, regular, 8f, TEXT_MUTED, margin + 158f, y, safe(item.getHsnCode(), "-"));
                drawText(cs, regular, 8.5f, TEXT_DARK, margin + 210f, y, item.getQuantity() + " " + item.getUnit().name());
                drawText(cs, regular, 8.5f, TEXT_DARK, margin + 280f, y, "INR " + item.getUnitPrice());
                drawText(cs, regular, 8.5f, TEXT_DARK, margin + 350f, y, "INR " + item.getTaxableValue());
                drawText(cs, regular, 8f, TEXT_MUTED, margin + 415f, y, item.getGstRate() + "%");
                drawText(cs, bold, 8.5f, TEXT_DARK, margin + 455f, y, "INR " + item.getLineTotal());
                y -= 18f;
            }

            if (y < 150f) {
                cs.close();
                page = new PDPage(PDRectangle.A4);
                doc.addPage(page);
                pages.add(page);
                cs = new PDPageContentStream(doc, page);
                y = PDRectangle.A4.getHeight() - 60f;
            }

            y -= 12f;
            cs.setStrokingColor(new Color(229, 231, 235));
            cs.moveTo(margin, y);
            cs.lineTo(margin + width, y);
            cs.stroke();

            y -= 20f;
            drawText(cs, regular, 9f, TEXT_DARK, margin + 300f, y, "Taxable Subtotal: INR " + invoice.getTaxableAmount());
            y -= 15f;
            drawText(cs, regular, 9f, TEXT_DARK, margin + 300f, y, "CGST: INR " + invoice.getCgstAmount() + " | SGST: INR " + invoice.getSgstAmount());
            y -= 15f;
            drawText(cs, regular, 9f, TEXT_DARK, margin + 300f, y, "IGST / UTGST: INR " + invoice.getIgstAmount().add(invoice.getUtgstAmount()));
            y -= 15f;
            drawText(cs, regular, 9f, TEXT_DARK, margin + 300f, y, "Delivery Charges: INR " + invoice.getDeliveryCharge());
            y -= 18f;
            drawText(cs, bold, 11f, BRAND_GREEN, margin + 300f, y, "GRAND TOTAL: INR " + invoice.getTotalAmount());

            y -= 26f;
            drawText(cs, regular, 8.5f, TEXT_DARK, margin, y,
                    "Payment Method: " + safe(invoice.getPaymentMethod()) + " | Payment Status: " + safe(invoice.getPaymentStatus()));
            y -= 14f;
            drawText(cs, regular, 8f, TEXT_MUTED, margin, y, "Billing Address: " + truncate(billingAddress, 85));
            y -= 14f;
            drawText(cs, regular, 7.8f, TEXT_MUTED, margin, y, "Terms: " + truncate(invoice.getTermsAndDeclarations(), 92));

            cs.close();

            // Page numbers footer across all pages
            for (int idx = 0; idx < pages.size(); idx++) {
                try (PDPageContentStream footer = new PDPageContentStream(doc, pages.get(idx), PDPageContentStream.AppendMode.APPEND, true)) {
                    drawText(footer, regular, 8f, TEXT_MUTED, margin, 24f,
                            sanitizeAscii(businessName + " - Computer Generated Billing Document | Page " + (idx + 1) + " of " + pages.size()));
                }
            }

            doc.save(baos);
            return baos.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to render PDF invoice", ex);
        }
    }

    private void drawTableHeader(PDPageContentStream cs, PDType1Font bold, float margin, float width, float y) throws IOException {
        cs.setNonStrokingColor(BRAND_GREEN);
        cs.addRect(margin, y - 4f, width, 18f);
        cs.fill();
        drawText(cs, bold, 8.5f, Color.WHITE, margin + 6f, y + 1f, "Product");
        drawText(cs, bold, 8.5f, Color.WHITE, margin + 158f, y + 1f, "HSN");
        drawText(cs, bold, 8.5f, Color.WHITE, margin + 210f, y + 1f, "Qty");
        drawText(cs, bold, 8.5f, Color.WHITE, margin + 280f, y + 1f, "Rate");
        drawText(cs, bold, 8.5f, Color.WHITE, margin + 350f, y + 1f, "Taxable");
        drawText(cs, bold, 8.5f, Color.WHITE, margin + 415f, y + 1f, "GST%");
        drawText(cs, bold, 8.5f, Color.WHITE, margin + 455f, y + 1f, "Total");
    }

    private void drawText(PDPageContentStream cs, PDType1Font font, float size, Color color, float x, float y, String text) throws IOException {
        cs.beginText();
        cs.setNonStrokingColor(color);
        cs.setFont(font, size);
        cs.newLineAtOffset(x, y);
        cs.showText(sanitizeAscii(text));
        cs.endText();
    }

    private String formatDocumentHeading(DocumentType type) {
        return switch (type) {
            case TAX_INVOICE -> "GST TAX INVOICE";
            case BILL_OF_SUPPLY -> "BILL OF SUPPLY";
            case INVOICE_CUM_BILL_OF_SUPPLY -> "INVOICE-CUM-BILL OF SUPPLY";
            case CREDIT_NOTE -> "CREDIT NOTE";
            case PAYMENT_RECEIPT -> "PAYMENT RECEIPT";
            default -> "COMMERCIAL INVOICE";
        };
    }

    private String sanitizeAscii(String value) {
        if (value == null) return "";
        return value.replace("₹", "INR ").replaceAll("[^\\x20-\\x7E]", " ").trim();
    }

    private String safe(String v) {
        return v == null ? "" : v;
    }

    private String safe(String v, String fallback) {
        return StringUtils.hasText(v) ? v : fallback;
    }

    private String truncate(String v, int max) {
        if (v == null) return "";
        String clean = v.replaceAll("[\\r\\n]+", " ").trim();
        return clean.length() > max ? clean.substring(0, max - 3) + "..." : clean;
    }
}
