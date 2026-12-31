package com.freshbulk.service;

import com.freshbulk.config.InventoryProperties;
import com.freshbulk.dto.inventory.InventoryAlertDto;
import com.freshbulk.entity.InventoryAlert;
import com.freshbulk.entity.InventoryBatch;
import com.freshbulk.entity.Product;
import com.freshbulk.entity.User;
import com.freshbulk.entity.UserRole;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.AlertStatus;
import com.freshbulk.enums.EmailType;
import com.freshbulk.enums.InventoryAlertType;
import com.freshbulk.enums.NotificationType;
import com.freshbulk.enums.RoleName;
import com.freshbulk.exception.ForbiddenActionException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.InventoryAlertRepository;
import com.freshbulk.repository.ProductRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.repository.UserRoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Evaluates stock levels after inventory mutations, deduplicates alerts via state transitions,
 * resolves cleared alerts upon replenishment, and dispatches in-app + email notifications.
 */
@Service
@RequiredArgsConstructor
public class InventoryAlertService {

    private final InventoryAlertRepository alertRepository;
    private final ProductRepository productRepository;
    private final UserRoleRepository userRoleRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final EmailNotificationService emailNotificationService;
    private final InventoryProperties inventoryProperties;

    @Transactional
    public void evaluateProductStockAlerts(Product product, BigDecimal sellableStock, Long actorUserId) {
        BigDecimal safeStock = sellableStock != null ? sellableStock : BigDecimal.ZERO;
        BigDecimal threshold = product.getLowStockThreshold() != null
                ? product.getLowStockThreshold()
                : inventoryProperties.getDefaultLowStockThreshold();

        User resolver = actorUserId != null ? userRepository.findById(actorUserId).orElse(null) : null;

        if (safeStock.compareTo(BigDecimal.ZERO) <= 0) {
            resolveOpenAlertsForType(product.getId(), InventoryAlertType.LOW_STOCK, resolver);
            ensureProductAlertOpen(
                    product,
                    InventoryAlertType.OUT_OF_STOCK,
                    BigDecimal.ZERO,
                    safeStock,
                    "Product '" + product.getName() + "' (" + product.getSku() + ") is now out of stock.",
                    EmailType.OUT_OF_STOCK_ALERT
            );
        } else if (safeStock.compareTo(threshold) <= 0) {
            resolveOpenAlertsForType(product.getId(), InventoryAlertType.OUT_OF_STOCK, resolver);
            ensureProductAlertOpen(
                    product,
                    InventoryAlertType.LOW_STOCK,
                    threshold,
                    safeStock,
                    "Low stock alert: '" + product.getName() + "' (" + product.getSku()
                            + ") sellable stock is " + safeStock + " " + product.getBaseUnit()
                            + " (threshold: " + threshold + ").",
                    EmailType.LOW_STOCK_ALERT
            );
        } else {
            resolveOpenAlertsForType(product.getId(), InventoryAlertType.LOW_STOCK, resolver);
            resolveOpenAlertsForType(product.getId(), InventoryAlertType.OUT_OF_STOCK, resolver);
        }
    }

    @Transactional
    public void createBatchExpiryAlert(
            InventoryBatch batch,
            InventoryAlertType alertType,
            String message,
            boolean sendEmail
    ) {
        var existing = alertRepository.findFirstByInventoryBatchIdAndAlertTypeAndAlertStatus(
                batch.getId(), alertType, AlertStatus.OPEN);
        if (existing.isPresent()) {
            return;
        }
        InventoryAlert alert = new InventoryAlert();
        alert.setProduct(batch.getProduct());
        alert.setInventoryBatch(batch);
        alert.setSupplier(batch.getSupplier() != null ? batch.getSupplier() : batch.getProduct().getSupplier());
        alert.setAlertType(alertType);
        alert.setAlertStatus(AlertStatus.OPEN);
        alert.setCurrentQuantity(batch.getSellableQuantity());
        alert.setMessage(message);
        alert.setEmailSent(sendEmail);
        if (sendEmail) {
            alert.setLastNotifiedAt(Instant.now());
        }
        InventoryAlert saved = alertRepository.save(alert);

        notifyManagers(
                batch.getProduct(),
                "Expiry Alert: " + batch.getProduct().getName(),
                message,
                NotificationType.EXPIRY_ALERT,
                "INVENTORY_BATCH",
                batch.getId(),
                sendEmail,
                EmailType.EXPIRY_ALERT,
                alertType.name(),
                "BATCH_EXPIRY:" + saved.getId()
        );
    }

    @Transactional(readOnly = true)
    public Page<InventoryAlertDto> searchAlerts(
            Long supplierId,
            InventoryAlertType alertType,
            AlertStatus alertStatus,
            Pageable pageable
    ) {
        return alertRepository.searchAlerts(supplierId, alertType, alertStatus, pageable)
                .map(this::toDto);
    }

    @Transactional
    public InventoryAlertDto updateAlertStatus(
            Long alertId,
            AlertStatus newStatus,
            Long requiredSupplierId,
            Long actorUserId
    ) {
        InventoryAlert alert = alertRepository.findById(alertId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory alert not found: " + alertId));
        if (requiredSupplierId != null && !alert.getSupplier().getId().equals(requiredSupplierId)) {
            throw new ForbiddenActionException("You can only update alerts for your own inventory");
        }
        alert.setAlertStatus(newStatus);
        if (newStatus == AlertStatus.RESOLVED) {
            alert.setResolvedAt(Instant.now());
            if (actorUserId != null) {
                alert.setResolvedBy(userRepository.findById(actorUserId).orElse(null));
            }
        }
        return toDto(alertRepository.save(alert));
    }

    private void ensureProductAlertOpen(
            Product product,
            InventoryAlertType alertType,
            BigDecimal threshold,
            BigDecimal currentStock,
            String message,
            EmailType emailType
    ) {
        var existingOpen = alertRepository.findFirstByProductIdAndAlertTypeAndAlertStatus(
                product.getId(), alertType, AlertStatus.OPEN);
        Instant now = Instant.now();

        if (existingOpen.isPresent()) {
            InventoryAlert openAlert = existingOpen.get();
            openAlert.setCurrentQuantity(currentStock);
            openAlert.setThresholdQuantity(threshold);
            openAlert.setMessage(message);
            alertRepository.save(openAlert);
            return;
        }

        Instant lastEmailAt = alertType == InventoryAlertType.OUT_OF_STOCK
                ? product.getLastOutOfStockAlertAt()
                : product.getLastLowStockAlertAt();
        boolean withinCooldown = lastEmailAt != null
                && lastEmailAt.plus(inventoryProperties.getAlertEmailCooldownMinutes(), ChronoUnit.MINUTES).isAfter(now);
        boolean shouldSendEmail = !withinCooldown;

        InventoryAlert alert = new InventoryAlert();
        alert.setProduct(product);
        alert.setSupplier(product.getSupplier());
        alert.setAlertType(alertType);
        alert.setAlertStatus(AlertStatus.OPEN);
        alert.setThresholdQuantity(threshold);
        alert.setCurrentQuantity(currentStock);
        alert.setMessage(message);
        alert.setEmailSent(shouldSendEmail);
        if (shouldSendEmail) {
            alert.setLastNotifiedAt(now);
            if (alertType == InventoryAlertType.OUT_OF_STOCK) {
                product.setLastOutOfStockAlertAt(now);
            } else {
                product.setLastLowStockAlertAt(now);
            }
            productRepository.save(product);
        }
        InventoryAlert saved = alertRepository.save(alert);

        notifyManagers(
                product,
                (alertType == InventoryAlertType.OUT_OF_STOCK ? "Out of Stock: " : "Low Stock: ") + product.getName(),
                message,
                alertType == InventoryAlertType.OUT_OF_STOCK ? NotificationType.INVENTORY_ALERT : NotificationType.LOW_STOCK,
                "PRODUCT",
                product.getId(),
                shouldSendEmail,
                emailType,
                alertType.name(),
                "INV_ALERT:" + saved.getId()
        );
    }

    private void resolveOpenAlertsForType(Long productId, InventoryAlertType type, User resolver) {
        List<InventoryAlert> openAlerts = alertRepository.findByProductIdAndAlertTypeAndAlertStatus(
                productId, type, AlertStatus.OPEN);
        Instant now = Instant.now();
        for (InventoryAlert alert : openAlerts) {
            alert.setAlertStatus(AlertStatus.RESOLVED);
            alert.setResolvedAt(now);
            alert.setResolvedBy(resolver);
            alertRepository.save(alert);
        }
    }

    private void notifyManagers(
            Product product,
            String title,
            String message,
            NotificationType notificationType,
            String refType,
            Long refId,
            boolean sendEmail,
            EmailType emailType,
            String alertTypeLabel,
            String eventPrefix
    ) {
        Set<Long> notifiedUserIds = new HashSet<>();

        User supplierUser = product.getSupplier() != null ? product.getSupplier().getUser() : null;
        if (supplierUser != null && supplierUser.getAccountStatus() == AccountStatus.ACTIVE
                && notifiedUserIds.add(supplierUser.getId())) {
            notificationService.notifyUser(supplierUser, title, message, notificationType, refType, refId);
            if (sendEmail) {
                emailNotificationService.queueInventoryAlert(
                        supplierUser,
                        eventPrefix + ":" + supplierUser.getId(),
                        emailType,
                        alertTypeLabel,
                        product.getName(),
                        product.getSku(),
                        message,
                        "/supplier/inventory"
                );
            }
        }

        for (RoleName roleName : Set.of(RoleName.ADMIN, RoleName.SUPER_ADMIN)) {
            Page<UserRole> adminRoles = userRoleRepository.findByRoleNameWithUser(roleName, Pageable.unpaged());
            for (UserRole ur : adminRoles) {
                User admin = ur.getUser();
                if (admin.getAccountStatus() == AccountStatus.ACTIVE && notifiedUserIds.add(admin.getId())) {
                    notificationService.notifyUser(admin, title, message, notificationType, refType, refId);
                    if (sendEmail) {
                        emailNotificationService.queueInventoryAlert(
                                admin,
                                eventPrefix + ":" + admin.getId(),
                                emailType,
                                alertTypeLabel,
                                product.getName(),
                                product.getSku(),
                                message,
                                "/admin/inventory"
                        );
                    }
                }
            }
        }
    }

    private InventoryAlertDto toDto(InventoryAlert a) {
        return InventoryAlertDto.builder()
                .id(a.getId())
                .productId(a.getProduct().getId())
                .productName(a.getProduct().getName())
                .productSku(a.getProduct().getSku())
                .batchId(a.getInventoryBatch() != null ? a.getInventoryBatch().getId() : null)
                .batchNumber(a.getInventoryBatch() != null ? a.getInventoryBatch().getBatchNumber() : null)
                .supplierId(a.getSupplier().getId())
                .supplierName(a.getSupplier().getSupplierName())
                .alertType(a.getAlertType())
                .alertStatus(a.getAlertStatus())
                .thresholdQuantity(a.getThresholdQuantity())
                .currentQuantity(a.getCurrentQuantity())
                .message(a.getMessage())
                .emailSent(a.isEmailSent())
                .lastNotifiedAt(a.getLastNotifiedAt())
                .resolvedAt(a.getResolvedAt())
                .createdAt(a.getCreatedAt())
                .build();
    }
}
