package com.freshbulk.service;

import com.freshbulk.config.StorageProperties;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Local filesystem product image storage with strict magic-byte validation,
 * dimension bounds, EXIF metadata stripping via re-encoding, and path-traversal guards.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LocalImageStorageService implements ImageStorageService {

    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "image/jpeg",
            "image/jpg",
            "image/png",
            "image/webp"
    );

    private final StorageProperties storageProperties;

    @Override
    public StoredImage storeProductImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Image file must not be empty");
        }
        if (file.getSize() > storageProperties.getMaxFileSizeBytes()) {
            throw new BadRequestException("Image file exceeds maximum allowed size of 5 MB");
        }

        String contentType = file.getContentType() != null
                ? file.getContentType().toLowerCase(Locale.ROOT)
                : "";
        if (!ALLOWED_CONTENT_TYPES.contains(contentType)) {
            throw new BadRequestException("Only JPG, JPEG, PNG, and WEBP images are supported");
        }

        byte[] rawBytes;
        try {
            rawBytes = file.getBytes();
        } catch (IOException ex) {
            throw new BadRequestException("Unable to read uploaded image");
        }

        ImageFormat detected = detectMagicFormat(rawBytes);
        if (detected == null) {
            throw new BadRequestException("Uploaded file content does not match a valid JPG, PNG, or WEBP image");
        }

        byte[] sanitizedBytes;
        if (detected == ImageFormat.WEBP) {
            validateWebpDimensions(rawBytes);
            sanitizedBytes = rawBytes;
        } else {
            sanitizedBytes = sanitizeAndReencodeRasterImage(rawBytes, detected);
        }

        String safeFilename = UUID.randomUUID() + "." + detected.extension;
        Path productsDir = resolveProductsDirectory();
        Path targetPath = productsDir.resolve(safeFilename).normalize();
        if (!targetPath.startsWith(productsDir)) {
            throw new BadRequestException("Invalid storage path");
        }

        try {
            Files.createDirectories(productsDir);
            Files.write(targetPath, sanitizedBytes);
        } catch (IOException ex) {
            log.error("Failed to store product image cleanly: {}", ex.getMessage());
            throw new BadRequestException("Failed to persist uploaded image");
        }

        String prefix = storageProperties.getPublicUrlPrefix();
        if (!prefix.endsWith("/")) {
            prefix = prefix + "/";
        }
        return new StoredImage(prefix + safeFilename, safeFilename, detected.mimeType);
    }

    @Override
    public Resource loadProductImage(String filename) {
        if (!StringUtils.hasText(filename)
                || filename.contains("..")
                || filename.contains("/")
                || filename.contains("\\")
                || !filename.matches("^[a-fA-F0-9\\-]+\\.(jpg|png|webp)$")) {
            throw new ResourceNotFoundException("Product image not found");
        }

        Path productsDir = resolveProductsDirectory();
        Path filePath = productsDir.resolve(filename).normalize();
        if (!filePath.startsWith(productsDir) || !Files.exists(filePath) || !Files.isRegularFile(filePath)) {
            throw new ResourceNotFoundException("Product image not found");
        }

        try {
            return new UrlResource(filePath.toUri());
        } catch (MalformedURLException ex) {
            throw new ResourceNotFoundException("Product image not found");
        }
    }

    @Override
    public void deleteProductImageByUrl(String imageUrl) {
        if (!StringUtils.hasText(imageUrl)) {
            return;
        }
        String prefix = storageProperties.getPublicUrlPrefix();
        if (!imageUrl.startsWith(prefix)) {
            return;
        }
        String filename = imageUrl.substring(prefix.length());
        if (!filename.matches("^[a-fA-F0-9\\-]+\\.(jpg|png|webp)$")) {
            return;
        }
        Path productsDir = resolveProductsDirectory();
        Path filePath = productsDir.resolve(filename).normalize();
        if (filePath.startsWith(productsDir)) {
            try {
                Files.deleteIfExists(filePath);
            } catch (IOException ex) {
                log.warn("Unable to delete image file {}: {}", filename, ex.getMessage());
            }
        }
    }

    private Path resolveProductsDirectory() {
        return Paths.get(storageProperties.getLocalDir(), "products").toAbsolutePath().normalize();
    }

    private byte[] sanitizeAndReencodeRasterImage(byte[] rawBytes, ImageFormat format) {
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(rawBytes));
            if (image == null || image.getWidth() <= 0 || image.getHeight() <= 0) {
                throw new BadRequestException("Corrupted or unreadable image file");
            }
            if (image.getWidth() > storageProperties.getMaxImageWidth()
                    || image.getHeight() > storageProperties.getMaxImageHeight()) {
                throw new BadRequestException(String.format(
                        "Image dimensions (%dx%d) exceed maximum %dx%d",
                        image.getWidth(),
                        image.getHeight(),
                        storageProperties.getMaxImageWidth(),
                        storageProperties.getMaxImageHeight()
                ));
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            if (format == ImageFormat.JPEG && image.getColorModel().hasAlpha()) {
                BufferedImage rgbCopy = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
                rgbCopy.getGraphics().drawImage(image, 0, 0, java.awt.Color.WHITE, null);
                ImageIO.write(rgbCopy, "jpg", out);
            } else {
                ImageIO.write(image, format == ImageFormat.PNG ? "png" : "jpg", out);
            }
            return out.toByteArray();
        } catch (BadRequestException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new BadRequestException("Unable to process uploaded image");
        }
    }

    private void validateWebpDimensions(byte[] bytes) {
        if (bytes.length < 30) {
            throw new BadRequestException("Invalid WEBP image");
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
        if (width <= 0 || height <= 0
                || width > storageProperties.getMaxImageWidth()
                || height > storageProperties.getMaxImageHeight()) {
            throw new BadRequestException("WEBP image dimensions exceed allowed limits or are invalid");
        }
    }

    private ImageFormat detectMagicFormat(byte[] bytes) {
        if (bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF
                && (bytes[1] & 0xFF) == 0xD8
                && (bytes[2] & 0xFF) == 0xFF) {
            return ImageFormat.JPEG;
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
            return ImageFormat.PNG;
        }
        if (bytes.length >= 12
                && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return ImageFormat.WEBP;
        }
        return null;
    }

    private enum ImageFormat {
        JPEG("jpg", "image/jpeg"),
        PNG("png", "image/png"),
        WEBP("webp", "image/webp");

        final String extension;
        final String mimeType;

        ImageFormat(String extension, String mimeType) {
            this.extension = extension;
            this.mimeType = mimeType;
        }
    }
}
