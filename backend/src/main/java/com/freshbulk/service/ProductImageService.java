package com.freshbulk.service;

import com.freshbulk.dto.product.ProductImageDto;
import com.freshbulk.dto.product.ProductImageReorderRequest;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.ProductImage;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.mapper.ProductMapper;
import com.freshbulk.repository.ProductImageRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * Manages product gallery images (upload, primary marking, ordering, and removal).
 */
@Service
@RequiredArgsConstructor
public class ProductImageService {

    private final ProductImageRepository imageRepository;
    private final ProductManagementService productManagementService;
    private final ImageStorageService storageService;
    private final ProductMapper productMapper;
    private final CatalogAuditService catalogAuditService;

    @Transactional
    public ProductImageDto uploadImage(
            Long productId,
            MultipartFile file,
            String altText,
            boolean markAsPrimary,
            Long actorUserId,
            Long requiredSupplierId,
            HttpServletRequest httpRequest
    ) {
        Product product = productManagementService.findAccessibleProduct(productId, requiredSupplierId);
        List<ProductImage> existing = imageRepository.findByProductIdOrderByDisplayOrderAsc(productId);

        ImageStorageService.StoredImage stored = storageService.storeProductImage(file);

        boolean shouldBePrimary = markAsPrimary || existing.isEmpty();
        if (shouldBePrimary) {
            for (ProductImage img : existing) {
                if (img.isPrimary()) {
                    img.setPrimary(false);
                    imageRepository.save(img);
                }
            }
        }

        ProductImage image = new ProductImage();
        image.setProduct(product);
        image.setImageUrl(stored.publicUrl());
        image.setAltText(StringUtils.hasText(altText) ? altText.trim() : product.getName());
        image.setDisplayOrder(existing.size());
        image.setPrimary(shouldBePrimary);
        ProductImage saved = imageRepository.save(image);

        catalogAuditService.record(
                actorUserId,
                "PRODUCT_IMAGE_UPLOADED",
                "PRODUCT",
                productId,
                null,
                Map.of("imageId", saved.getId(), "primary", saved.isPrimary()),
                "Product image uploaded",
                httpRequest
        );
        return productMapper.toImageDto(saved);
    }

    @Transactional
    public List<ProductImageDto> reorderAndSetPrimary(
            Long productId,
            ProductImageReorderRequest req,
            Long actorUserId,
            Long requiredSupplierId
    ) {
        productManagementService.findAccessibleProduct(productId, requiredSupplierId);
        List<ProductImage> images = imageRepository.findByProductIdOrderByDisplayOrderAsc(productId);

        if (req.getOrderedImageIds() != null && !req.getOrderedImageIds().isEmpty()) {
            for (ProductImage img : images) {
                int idx = req.getOrderedImageIds().indexOf(img.getId());
                if (idx >= 0) {
                    img.setDisplayOrder(idx);
                }
            }
        }

        if (req.getPrimaryImageId() != null) {
            for (ProductImage img : images) {
                img.setPrimary(img.getId().equals(req.getPrimaryImageId()));
            }
        }

        imageRepository.saveAll(images);
        return imageRepository.findByProductIdOrderByDisplayOrderAsc(productId)
                .stream()
                .map(productMapper::toImageDto)
                .toList();
    }

    @Transactional
    public void deleteImage(
            Long productId,
            Long imageId,
            Long actorUserId,
            Long requiredSupplierId,
            HttpServletRequest httpRequest
    ) {
        productManagementService.findAccessibleProduct(productId, requiredSupplierId);
        ProductImage image = imageRepository.findByIdAndProductId(imageId, productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product image not found"));
        String url = image.getImageUrl();
        boolean wasPrimary = image.isPrimary();

        imageRepository.delete(image);
        storageService.deleteProductImageByUrl(url);

        if (wasPrimary) {
            List<ProductImage> remaining = imageRepository.findByProductIdOrderByDisplayOrderAsc(productId);
            if (!remaining.isEmpty()) {
                remaining.get(0).setPrimary(true);
                imageRepository.save(remaining.get(0));
            }
        }

        catalogAuditService.record(
                actorUserId,
                "PRODUCT_IMAGE_DELETED",
                "PRODUCT",
                productId,
                Map.of("imageId", imageId),
                null,
                "Product image deleted",
                httpRequest
        );
    }
}
