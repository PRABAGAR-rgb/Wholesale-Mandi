package com.freshbulk.service;

import com.freshbulk.config.KycProperties;
import com.freshbulk.enums.KycDocumentType;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Isolated storage manager separating ordinary profile photos (storage/profile-photos/)
 * from confidential encrypted KYC documents (storage/private/kyc/*).
 * Performs magic-byte validation, EXIF/metadata stripping via re-encoding, PDF structure checks,
 * HTML/SVG/script rejection, and path-traversal protection.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentStorageService {

    private static final Set<String> PHOTO_MIME_TYPES = Set.of(
            "image/jpeg", "image/jpg", "image/png", "image/webp"
    );

    private static final Set<String> DOC_MIME_TYPES = Set.of(
            "image/jpeg", "image/jpg", "image/png", "image/webp", "application/pdf"
    );

    private static final int MAX_DOC_IMAGE_DIM = 8192;

    private final KycProperties kycProperties;
    private final SensitiveDataEncryptionService encryptionService;

    public StoredProfilePhoto storeProfilePhoto(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Profile photo file must not be empty.");
        }
        if (file.getSize() > kycProperties.getMaxProfilePhotoBytes()) {
            throw new BadRequestException("Profile photo exceeds maximum allowed size of 5 MB.");
        }

        String declaredMime = file.getContentType() != null ? file.getContentType().toLowerCase(Locale.ROOT) : "";
        if (!PHOTO_MIME_TYPES.contains(declaredMime)) {
            throw new BadRequestException("Only JPG, JPEG, PNG, and WEBP profile photos are supported.");
        }

        byte[] rawBytes = readFileBytes(file);
        rejectSuspiciousTextPayloads(rawBytes);

        FileKind detected = detectMagicKind(rawBytes);
        if (detected == null || detected == FileKind.PDF) {
            throw new BadRequestException("Uploaded profile photo does not match a valid JPG, PNG, or WEBP image.");
        }

        int targetPx = Math.max(128, Math.min(1024, kycProperties.getProfilePhotoTargetPixels()));
        ProcessedPhoto processed = processProfilePhoto(rawBytes, detected, targetPx);

        String storageKey = UUID.randomUUID() + "." + processed.extension;
        Path photoDir = resolveProfilePhotosDir();
        Path destination = photoDir.resolve(storageKey).normalize();
        if (!destination.startsWith(photoDir)) {
            throw new BadRequestException("Invalid profile photo storage path.");
        }

        try {
            Files.createDirectories(photoDir);
            Files.write(destination, processed.bytes);
        } catch (IOException ex) {
            log.error("Unable to persist sanitized profile photo: {}", ex.getMessage());
            throw new BadRequestException("Unable to store profile photo.");
        }

        String checksum = sha256Hex(processed.bytes);
        return new StoredProfilePhoto(
                storageKey,
                processed.mimeType,
                processed.bytes.length,
                processed.width,
                processed.height,
                checksum
        );
    }

    public Resource loadProfilePhoto(String storageKey) {
        if (!StringUtils.hasText(storageKey)
                || storageKey.contains("..")
                || storageKey.contains("/")
                || storageKey.contains("\\")
                || !storageKey.matches("^[a-fA-F0-9\\-]+\\.(jpg|png|webp)$")) {
            throw new ResourceNotFoundException("Profile photo not found.");
        }
        Path photoDir = resolveProfilePhotosDir();
        Path filePath = photoDir.resolve(storageKey).normalize();
        if (!filePath.startsWith(photoDir) || !Files.exists(filePath) || !Files.isRegularFile(filePath)) {
            throw new ResourceNotFoundException("Profile photo not found.");
        }
        try {
            return new ByteArrayResource(Files.readAllBytes(filePath));
        } catch (IOException ex) {
            throw new ResourceNotFoundException("Profile photo not readable.");
        }
    }

    public void deleteProfilePhoto(String storageKey) {
        if (!StringUtils.hasText(storageKey) || !storageKey.matches("^[a-fA-F0-9\\-]+\\.(jpg|png|webp)$")) {
            return;
        }
        Path photoDir = resolveProfilePhotosDir();
        Path filePath = photoDir.resolve(storageKey).normalize();
        if (filePath.startsWith(photoDir)) {
            try {
                Files.deleteIfExists(filePath);
            } catch (IOException ex) {
                log.warn("Unable to delete prior profile photo {}: {}", storageKey, ex.getMessage());
            }
        }
    }

    public StoredEncryptedDocument storeKycDocument(KycDocumentType documentType, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Document file must not be empty.");
        }
        if (file.getSize() > kycProperties.getMaxDocumentBytes()) {
            throw new BadRequestException("Document exceeds maximum allowed size of 10 MB.");
        }

        String declaredMime = file.getContentType() != null ? file.getContentType().toLowerCase(Locale.ROOT) : "";
        if (!DOC_MIME_TYPES.contains(declaredMime)) {
            throw new BadRequestException("Only JPG, JPEG, PNG, WEBP, and PDF files are supported for KYC documents.");
        }

        byte[] rawBytes = readFileBytes(file);
        rejectSuspiciousTextPayloads(rawBytes);

        FileKind detected = detectMagicKind(rawBytes);
        if (detected == null) {
            throw new BadRequestException("Uploaded document content does not match valid JPG, PNG, WEBP, or PDF signatures.");
        }

        byte[] sanitizedPayload;
        if (detected == FileKind.PDF) {
            if (!"application/pdf".equals(declaredMime)) {
                throw new BadRequestException("Content type mismatch for PDF upload.");
            }
            validatePdfBytes(rawBytes);
            sanitizedPayload = rawBytes;
        } else if (detected == FileKind.WEBP) {
            validateWebpBounds(rawBytes, MAX_DOC_IMAGE_DIM);
            sanitizedPayload = rawBytes;
        } else {
            sanitizedPayload = reencodeDocumentRaster(rawBytes, detected);
        }

        String checksum = sha256Hex(sanitizedPayload);
        byte[] encryptedBytes = encryptionService.encryptBytes(sanitizedPayload);

        String subFolder = resolveCategorySubfolder(documentType);
        String storageKey = subFolder + "/" + UUID.randomUUID() + ".enc";
        Path privateKycRoot = resolvePrivateKycRoot();
        Path destination = privateKycRoot.resolve(storageKey).normalize();
        if (!destination.startsWith(privateKycRoot)) {
            throw new BadRequestException("Invalid private KYC storage path.");
        }

        try {
            Files.createDirectories(destination.getParent());
            Files.write(destination, encryptedBytes);
        } catch (IOException ex) {
            log.error("Failed to persist encrypted KYC document cleanly: {}", ex.getMessage());
            throw new BadRequestException("Failed to persist confidential KYC document.");
        }

        return new StoredEncryptedDocument(
                storageKey,
                sanitizeOriginalFilename(file.getOriginalFilename(), detected.extension),
                detected.mimeType,
                sanitizedPayload.length,
                checksum
        );
    }

    public byte[] loadDecryptedKycDocument(String storageKey) {
        if (!StringUtils.hasText(storageKey)
                || storageKey.contains("..")
                || storageKey.contains("\\")
                || !storageKey.matches("^(identity|pan|driving-licence|vehicle-rc|insurance|other)/[a-fA-F0-9\\-]+\\.enc$")) {
            throw new ResourceNotFoundException("KYC document asset not found.");
        }

        Path privateKycRoot = resolvePrivateKycRoot();
        Path source = privateKycRoot.resolve(storageKey).normalize();
        if (!source.startsWith(privateKycRoot) || !Files.exists(source) || !Files.isRegularFile(source)) {
            throw new ResourceNotFoundException("KYC document asset not found.");
        }

        try {
            byte[] encrypted = Files.readAllBytes(source);
            return encryptionService.decryptBytes(encrypted);
        } catch (IOException ex) {
            throw new ResourceNotFoundException("Unable to load confidential KYC document.");
        }
    }

    public void deleteEncryptedKycDocument(String storageKey) {
        if (!StringUtils.hasText(storageKey)
                || !storageKey.matches("^(identity|pan|driving-licence|vehicle-rc|insurance|other)/[a-fA-F0-9\\-]+\\.enc$")) {
            return;
        }
        Path privateKycRoot = resolvePrivateKycRoot();
        Path target = privateKycRoot.resolve(storageKey).normalize();
        if (target.startsWith(privateKycRoot)) {
            try {
                Files.deleteIfExists(target);
            } catch (IOException ex) {
                log.warn("Unable to delete KYC file {}: {}", storageKey, ex.getMessage());
            }
        }
    }

    private Path resolveProfilePhotosDir() {
        return Paths.get(kycProperties.getStorageDir(), "profile-photos").toAbsolutePath().normalize();
    }

    private Path resolvePrivateKycRoot() {
        return Paths.get(kycProperties.getStorageDir(), "private", "kyc").toAbsolutePath().normalize();
    }

    private String resolveCategorySubfolder(KycDocumentType type) {
        return switch (type) {
            case AADHAAR_CARD, ALT_GOVERNMENT_ID -> "identity";
            case PAN_CARD -> "pan";
            case DRIVING_LICENCE -> "driving-licence";
            case VEHICLE_RC -> "vehicle-rc";
            case VEHICLE_INSURANCE -> "insurance";
            default -> "other";
        };
    }

    private byte[] readFileBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException ex) {
            throw new BadRequestException("Unable to read uploaded file payload.");
        }
    }

    private void rejectSuspiciousTextPayloads(byte[] bytes) {
        int inspectLen = Math.min(bytes.length, 512);
        String prefix = new String(bytes, 0, inspectLen, StandardCharsets.UTF_8).toLowerCase(Locale.ROOT);
        if (prefix.contains("<svg") || prefix.contains("<html") || prefix.contains("<script") || prefix.startsWith("mz")) {
            throw new BadRequestException("Potentially unsafe executable or script payload rejected.");
        }
    }

    private void validatePdfBytes(byte[] bytes) {
        try (PDDocument doc = Loader.loadPDF(bytes)) {
            if (doc.getNumberOfPages() <= 0 || doc.getNumberOfPages() > 20) {
                throw new BadRequestException("Uploaded PDF must contain between 1 and 20 valid pages.");
            }
        } catch (BadRequestException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BadRequestException("Uploaded file is not a valid readable PDF document.");
        }
    }

    private ProcessedPhoto processProfilePhoto(byte[] rawBytes, FileKind kind, int targetPx) {
        if (kind == FileKind.WEBP) {
            int[] dims = validateWebpBounds(rawBytes, 4096);
            return new ProcessedPhoto(rawBytes, "webp", "image/webp", dims[0], dims[1]);
        }
        try {
            BufferedImage src = ImageIO.read(new ByteArrayInputStream(rawBytes));
            if (src == null || src.getWidth() <= 0 || src.getHeight() <= 0) {
                throw new BadRequestException("Unreadable image payload.");
            }
            if (src.getWidth() > 4096 || src.getHeight() > 4096) {
                throw new BadRequestException("Profile photo exceeds maximum dimensions (4096x4096).");
            }
            int size = Math.min(targetPx, Math.max(src.getWidth(), src.getHeight()));
            int imageType = kind == FileKind.PNG && src.getColorModel().hasAlpha()
                    ? BufferedImage.TYPE_INT_ARGB
                    : BufferedImage.TYPE_INT_RGB;
            BufferedImage scaled = new BufferedImage(size, size, imageType);
            Graphics2D g2d = scaled.createGraphics();
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            if (imageType == BufferedImage.TYPE_INT_RGB) {
                g2d.setColor(Color.WHITE);
                g2d.fillRect(0, 0, size, size);
            }
            g2d.drawImage(src, 0, 0, size, size, null);
            g2d.dispose();

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            String fmt = kind == FileKind.PNG ? "png" : "jpg";
            ImageIO.write(scaled, fmt, out);
            return new ProcessedPhoto(out.toByteArray(), fmt, kind.mimeType, size, size);
        } catch (BadRequestException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new BadRequestException("Unable to sanitize profile photo.");
        }
    }

    private byte[] reencodeDocumentRaster(byte[] rawBytes, FileKind kind) {
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(rawBytes));
            if (img == null || img.getWidth() <= 0 || img.getHeight() <= 0) {
                throw new BadRequestException("Corrupted or unreadable document image.");
            }
            if (img.getWidth() > MAX_DOC_IMAGE_DIM || img.getHeight() > MAX_DOC_IMAGE_DIM) {
                throw new BadRequestException("Document image dimensions exceed 8192x8192 limit.");
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            if (kind == FileKind.JPEG && img.getColorModel().hasAlpha()) {
                BufferedImage rgb = new BufferedImage(img.getWidth(), img.getHeight(), BufferedImage.TYPE_INT_RGB);
                Graphics2D g = rgb.createGraphics();
                g.drawImage(img, 0, 0, Color.WHITE, null);
                g.dispose();
                ImageIO.write(rgb, "jpg", out);
            } else {
                ImageIO.write(img, kind == FileKind.PNG ? "png" : "jpg", out);
            }
            return out.toByteArray();
        } catch (BadRequestException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new BadRequestException("Unable to process KYC image.");
        }
    }

    private int[] validateWebpBounds(byte[] bytes, int maxDim) {
        if (bytes.length < 30) {
            throw new BadRequestException("Invalid WEBP payload.");
        }
        String chunk = new String(bytes, 12, 4, StandardCharsets.US_ASCII);
        int width = 0;
        int height = 0;
        if ("VP8X".equals(chunk) && bytes.length >= 30) {
            width = 1 + ((bytes[24] & 0xFF) | ((bytes[25] & 0xFF) << 8) | ((bytes[26] & 0xFF) << 16));
            height = 1 + ((bytes[27] & 0xFF) | ((bytes[28] & 0xFF) << 8) | ((bytes[29] & 0xFF) << 16));
        } else if ("VP8L".equals(chunk) && bytes.length >= 25) {
            int b1 = bytes[21] & 0xFF;
            int b2 = bytes[22] & 0xFF;
            int b3 = bytes[23] & 0xFF;
            int b4 = bytes[24] & 0xFF;
            width = 1 + (((b2 & 0x3F) << 8) | b1);
            height = 1 + (((b4 & 0x0F) << 10) | (b3 << 2) | ((b2 & 0xC0) >> 6));
        } else if ("VP8 ".equals(chunk) && bytes.length >= 30) {
            width = ((bytes[26] & 0xFF) | ((bytes[27] & 0xFF) << 8)) & 0x3FFF;
            height = ((bytes[28] & 0xFF) | ((bytes[29] & 0xFF) << 8)) & 0x3FFF;
        }
        if (width <= 0 || height <= 0 || width > maxDim || height > maxDim) {
            throw new BadRequestException("WEBP dimensions are invalid or exceed allowed limits.");
        }
        return new int[]{width, height};
    }

    private FileKind detectMagicKind(byte[] bytes) {
        if (bytes.length >= 5
                && bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F' && bytes[4] == '-') {
            return FileKind.PDF;
        }
        if (bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF
                && (bytes[1] & 0xFF) == 0xD8
                && (bytes[2] & 0xFF) == 0xFF) {
            return FileKind.JPEG;
        }
        if (bytes.length >= 8
                && (bytes[0] & 0xFF) == 0x89
                && bytes[1] == 0x50
                && bytes[2] == 0x4E
                && bytes[3] == 0x47
                && bytes[4] == 0x0D
                && bytes[5] == 0x0A
                && bytes[6] == 0x1A
                && bytes[7] == 0x0A) {
            return FileKind.PNG;
        }
        if (bytes.length >= 12
                && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return FileKind.WEBP;
        }
        return null;
    }

    private String sanitizeOriginalFilename(String original, String fallbackExt) {
        if (!StringUtils.hasText(original)) {
            return "document." + fallbackExt;
        }
        String base = original.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (base.length() > 140) {
            base = base.substring(0, 140);
        }
        return base;
    }

    private String sha256Hex(byte[] bytes) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private enum FileKind {
        JPEG("jpg", "image/jpeg"),
        PNG("png", "image/png"),
        WEBP("webp", "image/webp"),
        PDF("pdf", "application/pdf");

        final String extension;
        final String mimeType;

        FileKind(String extension, String mimeType) {
            this.extension = extension;
            this.mimeType = mimeType;
        }
    }

    private record ProcessedPhoto(byte[] bytes, String extension, String mimeType, int width, int height) {
    }

    public record StoredProfilePhoto(
            String storageKey,
            String contentType,
            long fileSize,
            int widthPx,
            int heightPx,
            String sha256Checksum
    ) {
    }

    public record StoredEncryptedDocument(
            String storageKey,
            String sanitizedFilename,
            String contentType,
            long fileSize,
            String sha256Checksum
    ) {
    }
}
