package com.freshbulk.service;

import com.freshbulk.entity.NotificationPreference;
import com.freshbulk.entity.User;
import com.freshbulk.enums.NotificationType;
import com.freshbulk.repository.NotificationPreferenceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;

/**
 * Domain-level transactional outbox triggers for authentication, onboarding, approval,
 * and account-security email notifications.
 */
@Service
@RequiredArgsConstructor
public class EmailNotificationService {

    private final EmailOutboxService outboxService;
    private final NotificationPreferenceRepository preferenceRepository;

    public void queueEmailVerificationOtp(User user, String otp, String rawToken, int expiryMinutes, Instant expiresAt) {
        String actionUrl = "/verify-email?email=" + urlEncode(user.getEmail());
        outboxService.enqueueEmail(
                null,
                user,
                user.getEmail(),
                com.freshbulk.enums.EmailType.EMAIL_VERIFICATION,
                "email-verification",
                "Verify Your Email | Arun Wholesale Mandi",
                Map.of(
                        "recipientName", user.getFullName(),
                        "otpCode", otp,
                        "expiryMinutes", expiryMinutes,
                        "actionUrl", buildFrontendUrl(actionUrl + (rawToken != null ? "&token=" + rawToken : ""))
                ),
                true,
                expiresAt
        );
    }

    public void queueWelcomeEmail(User user, boolean pendingAdminApproval) {
        outboxService.enqueueEmail(
                "WELCOME:" + user.getId(),
                user,
                user.getEmail(),
                com.freshbulk.enums.EmailType.WELCOME,
                "welcome",
                "Welcome to Arun Wholesale Mandi",
                Map.of(
                        "recipientName", user.getFullName(),
                        "pendingApproval", pendingAdminApproval,
                        "actionUrl", buildFrontendUrl(pendingAdminApproval ? "/pending-approval" : "/login")
                ),
                false,
                null
        );
    }

    public void queuePasswordResetOtp(User user, String otp, int expiryMinutes, Instant expiresAt) {
        outboxService.enqueueEmail(
                null,
                user,
                user.getEmail(),
                com.freshbulk.enums.EmailType.PASSWORD_RESET,
                "password-reset",
                "Arun Wholesale Mandi - Password Reset OTP",
                Map.of(
                        "recipientName", user.getFullName(),
                        "otpCode", otp,
                        "expiryMinutes", expiryMinutes,
                        "actionUrl", buildFrontendUrl("/verify-reset-otp?email=" + urlEncode(user.getEmail()))
                ),
                true,
                expiresAt
        );
    }

    public void queuePasswordChangedEmail(User user) {
        outboxService.enqueueEmail(
                null,
                user,
                user.getEmail(),
                com.freshbulk.enums.EmailType.PASSWORD_CHANGED,
                "password-changed",
                "Arun Wholesale Mandi - Password Updated",
                Map.of(
                        "recipientName", user.getFullName(),
                        "actionUrl", buildFrontendUrl("/login")
                ),
                false,
                null
        );
    }

    public void queueLoginAlertIfAllowed(
            User user,
            String sessionId,
            String browserLabel,
            String deviceSummary,
            boolean globallyEnabled
    ) {
        if (!globallyEnabled) {
            return;
        }
        boolean userAllowsLoginAlert = preferenceRepository.findByUserId(user.getId())
                .map(NotificationPreference::isLoginAlertEnabled)
                .orElse(true);
        if (!userAllowsLoginAlert) {
            return;
        }

        outboxService.enqueueEmail(
                "LOGIN_ALERT:" + sessionId,
                user,
                user.getEmail(),
                com.freshbulk.enums.EmailType.LOGIN_ALERT,
                "login-alert",
                "Arun Wholesale Mandi - New Sign-In Alert",
                Map.of(
                        "recipientName", user.getFullName(),
                        "loginTime", Instant.now().toString(),
                        "browserLabel", browserLabel != null ? browserLabel : "Web Browser",
                        "deviceSummary", deviceSummary != null ? deviceSummary : "Desktop",
                        "actionUrl", buildFrontendUrl("/profile/security")
                ),
                false,
                null
        );
    }

    public void queueSupplierRegistrationToAdmins(User adminUser, String businessName, String applicantName, Long supplierProfileId) {
        outboxService.enqueueEmail(
                "SUP_REG_NOTICE:" + supplierProfileId + ":" + adminUser.getId(),
                adminUser,
                adminUser.getEmail(),
                com.freshbulk.enums.EmailType.SUPPLIER_REGISTRATION,
                "supplier-registration",
                "Arun Wholesale Mandi - New Supplier Application",
                Map.of(
                        "recipientName", adminUser.getFullName(),
                        "businessName", businessName,
                        "applicantName", applicantName,
                        "actionUrl", buildFrontendUrl("/admin/suppliers")
                ),
                false,
                null
        );
    }

    public void queueBusinessOwnerNotificationForSupplier(String businessName, String applicantName, Long supplierProfileId) {
        String businessEmail = mailConfig.getEffectiveBusinessNotificationEmail();
        if (!org.springframework.util.StringUtils.hasText(businessEmail)) {
            return;
        }
        outboxService.enqueueEmail(
                "BIZ_SUP_REG:" + supplierProfileId,
                null,
                businessEmail,
                com.freshbulk.enums.EmailType.SUPPLIER_REGISTRATION,
                "supplier-registration",
                "Arun Wholesale Mandi - New Supplier Registration Notice",
                Map.of(
                        "recipientName", "Business Operations",
                        "businessName", businessName,
                        "applicantName", applicantName,
                        "actionUrl", buildFrontendUrl("/admin/suppliers")
                ),
                false,
                null
        );
    }

    public void queueBusinessOwnerNotificationForDeliveryPartner(String applicantName, String vehicleType, Long profileId) {
        String businessEmail = mailConfig.getEffectiveBusinessNotificationEmail();
        if (!org.springframework.util.StringUtils.hasText(businessEmail)) {
            return;
        }
        outboxService.enqueueEmail(
                "BIZ_DEL_REG:" + profileId,
                null,
                businessEmail,
                com.freshbulk.enums.EmailType.DELIVERY_PARTNER_REGISTRATION,
                "delivery-partner-registration",
                "Arun Wholesale Mandi - New Delivery Partner Registration Notice",
                Map.of(
                        "recipientName", "Business Operations",
                        "applicantName", applicantName,
                        "vehicleType", vehicleType,
                        "actionUrl", buildFrontendUrl("/admin/delivery-partners")
                ),
                false,
                null
        );
    }

    public void queueDeliveryRegistrationToAdmins(User adminUser, String applicantName, String vehicleType, Long profileId) {
        outboxService.enqueueEmail(
                "DEL_REG_NOTICE:" + profileId + ":" + adminUser.getId(),
                adminUser,
                adminUser.getEmail(),
                com.freshbulk.enums.EmailType.DELIVERY_PARTNER_REGISTRATION,
                "delivery-partner-registration",
                "Arun Wholesale Mandi - New Delivery Partner Application",
                Map.of(
                        "recipientName", adminUser.getFullName(),
                        "applicantName", applicantName,
                        "vehicleType", vehicleType,
                        "actionUrl", buildFrontendUrl("/admin/delivery-partners")
                ),
                false,
                null
        );
    }

    public void queueSupplierApproved(User supplierUser, String businessName) {
        outboxService.enqueueEmail(
                null,
                supplierUser,
                supplierUser.getEmail(),
                com.freshbulk.enums.EmailType.SUPPLIER_APPROVED,
                "supplier-approved",
                "Arun Wholesale Mandi - Supplier Application Approved",
                Map.of(
                        "recipientName", supplierUser.getFullName(),
                        "businessName", businessName,
                        "actionUrl", buildFrontendUrl("/login")
                ),
                false,
                null
        );
    }

    public void queueSupplierRejected(User supplierUser, String reason) {
        outboxService.enqueueEmail(
                null,
                supplierUser,
                supplierUser.getEmail(),
                com.freshbulk.enums.EmailType.SUPPLIER_REJECTED,
                "supplier-rejected",
                "Arun Wholesale Mandi - Supplier Application Update",
                Map.of(
                        "recipientName", supplierUser.getFullName(),
                        "reason", reason
                ),
                false,
                null
        );
    }

    public void queueDeliveryPartnerApproved(User partnerUser) {
        outboxService.enqueueEmail(
                null,
                partnerUser,
                partnerUser.getEmail(),
                com.freshbulk.enums.EmailType.DELIVERY_PARTNER_APPROVED,
                "delivery-partner-approved",
                "Arun Wholesale Mandi - Delivery Partner Approved",
                Map.of(
                        "recipientName", partnerUser.getFullName(),
                        "actionUrl", buildFrontendUrl("/login")
                ),
                false,
                null
        );
    }

    public void queueDeliveryPartnerRejected(User partnerUser, String reason) {
        outboxService.enqueueEmail(
                null,
                partnerUser,
                partnerUser.getEmail(),
                com.freshbulk.enums.EmailType.DELIVERY_PARTNER_REJECTED,
                "delivery-partner-rejected",
                "Arun Wholesale Mandi - Delivery Partner Application Update",
                Map.of(
                        "recipientName", partnerUser.getFullName(),
                        "reason", reason
                ),
                false,
                null
        );
    }

    public void queueAdminInvitation(User adminUser, String rawToken) {
        outboxService.enqueueEmail(
                null,
                adminUser,
                adminUser.getEmail(),
                com.freshbulk.enums.EmailType.ADMIN_INVITATION,
                "admin-invitation",
                "Arun Wholesale Mandi - Administrator Account Invitation",
                Map.of(
                        "recipientName", adminUser.getFullName(),
                        "actionUrl", buildFrontendUrl("/accept-invitation?token=" + rawToken)
                ),
                true,
                Instant.now().plus(24, java.time.temporal.ChronoUnit.HOURS)
        );
    }

    public void queueAccountSuspendedOrBlocked(User user, String statusLabel, String reason) {
        outboxService.enqueueEmail(
                null,
                user,
                user.getEmail(),
                com.freshbulk.enums.EmailType.ACCOUNT_SUSPENDED,
                "account-suspended",
                "Arun Wholesale Mandi - Account Status Notice",
                Map.of(
                        "recipientName", user.getFullName(),
                        "statusLabel", statusLabel,
                        "reason", reason != null ? reason : "Administrative status update"
                ),
                false,
                null
        );
    }

    public void queueAccountReactivated(User user) {
        outboxService.enqueueEmail(
                null,
                user,
                user.getEmail(),
                com.freshbulk.enums.EmailType.ACCOUNT_REACTIVATED,
                "account-status-update",
                "Arun Wholesale Mandi - Account Reactivated",
                Map.of(
                        "recipientName", user.getFullName(),
                        "statusMessage", "Your Arun Wholesale Mandi account has been reactivated. You may sign in again.",
                        "actionUrl", buildFrontendUrl("/login")
                ),
                false,
                null
        );
    }

    public void queueProductSubmittedToAdmin(
            User adminUser,
            Long productId,
            String productName,
            String productSku,
            String supplierName,
            String priceSummary
    ) {
        outboxService.enqueueEmail(
                "PROD_SUBMIT:" + productId + ":" + adminUser.getId() + ":" + System.currentTimeMillis() / 60000,
                adminUser,
                adminUser.getEmail(),
                com.freshbulk.enums.EmailType.PRODUCT_SUBMITTED,
                "product-submitted",
                "Arun Wholesale Mandi - Product Submitted for Approval",
                Map.of(
                        "recipientName", adminUser.getFullName(),
                        "productName", productName,
                        "productSku", productSku,
                        "supplierName", supplierName,
                        "priceSummary", priceSummary,
                        "actionUrl", buildFrontendUrl("/admin/product-approvals")
                ),
                false,
                null
        );
    }

    public void queueProductApproved(User supplierUser, Long productId, String productName, String productSku, String comments) {
        outboxService.enqueueEmail(
                null,
                supplierUser,
                supplierUser.getEmail(),
                com.freshbulk.enums.EmailType.PRODUCT_APPROVED,
                "product-approved",
                "Arun Wholesale Mandi - Product Approved: " + productName,
                Map.of(
                        "recipientName", supplierUser.getFullName(),
                        "productName", productName,
                        "productSku", productSku,
                        "comments", comments != null ? comments : "",
                        "actionUrl", buildFrontendUrl("/supplier/products")
                ),
                false,
                null
        );
    }

    public void queueProductRejected(User supplierUser, Long productId, String productName, String productSku, String reason) {
        outboxService.enqueueEmail(
                null,
                supplierUser,
                supplierUser.getEmail(),
                com.freshbulk.enums.EmailType.PRODUCT_REJECTED,
                "product-rejected",
                "Arun Wholesale Mandi - Product Update Requested: " + productName,
                Map.of(
                        "recipientName", supplierUser.getFullName(),
                        "productName", productName,
                        "productSku", productSku,
                        "reason", reason != null ? reason : "Requires revision",
                        "actionUrl", buildFrontendUrl("/supplier/products")
                ),
                false,
                null
        );
    }

    public void queueInventoryAlert(
            User targetUser,
            String eventId,
            com.freshbulk.enums.EmailType emailType,
            String alertTypeLabel,
            String productName,
            String productSku,
            String alertMessage,
            String actionPath
    ) {
        if (emailType == com.freshbulk.enums.EmailType.LOW_STOCK_ALERT
                || emailType == com.freshbulk.enums.EmailType.OUT_OF_STOCK_ALERT) {
            boolean allowed = preferenceRepository.findByUserId(targetUser.getId())
                    .map(NotificationPreference::isProductAvailabilityAlertEnabled)
                    .orElse(true);
            if (!allowed) {
                return;
            }
        }
        outboxService.enqueueEmail(
                eventId,
                targetUser,
                targetUser.getEmail(),
                emailType,
                "inventory-alert",
                "Arun Wholesale Mandi - Inventory Alert: " + productName,
                Map.of(
                        "recipientName", targetUser.getFullName(),
                        "alertType", alertTypeLabel,
                        "productName", productName,
                        "productSku", productSku,
                        "alertMessage", alertMessage,
                        "actionUrl", buildFrontendUrl(actionPath)
                ),
                false,
                null
        );
    }

    public void queuePriceUpdateAlert(
            User targetUser,
            String productName,
            String productSku,
            String oldPriceText,
            String newPriceText,
            String reason,
            String productSlug
    ) {
        boolean allowed = preferenceRepository.findByUserId(targetUser.getId())
                .map(NotificationPreference::isMarketPriceAlertEnabled)
                .orElse(true);
        if (!allowed) {
            return;
        }
        outboxService.enqueueEmail(
                null,
                targetUser,
                targetUser.getEmail(),
                com.freshbulk.enums.EmailType.PRICE_UPDATE_ALERT,
                "price-update-alert",
                "Arun Wholesale Mandi - Price Update: " + productName,
                Map.of(
                        "recipientName", targetUser.getFullName(),
                        "productName", productName,
                        "productSku", productSku,
                        "oldPriceText", oldPriceText,
                        "newPriceText", newPriceText,
                        "reason", reason != null ? reason : "Daily price update",
                        "actionUrl", buildFrontendUrl("/products/" + productSlug)
                ),
                false,
                null
        );
    }

    public void queueOrderConfirmationEmail(
            User customer,
            Long orderId,
            String orderNumber,
            int itemCount,
            String deliveryMethod,
            String scheduledDateText,
            String paymentMethod,
            String totalAmountText
    ) {
        java.util.Map<String, Object> vars = new java.util.LinkedHashMap<>();
        vars.put("recipientName", customer.getFullName());
        vars.put("orderNumber", orderNumber);
        vars.put("itemCount", itemCount);
        vars.put("deliveryMethod", deliveryMethod);
        if (scheduledDateText != null) {
            vars.put("scheduledDateText", scheduledDateText);
        }
        vars.put("paymentMethod", paymentMethod);
        vars.put("totalAmount", totalAmountText);
        vars.put("actionUrl", buildFrontendUrl("/orders/" + orderNumber));

        outboxService.enqueueEmail(
                "ORDER_CONFIRMED:" + orderId,
                customer,
                customer.getEmail(),
                com.freshbulk.enums.EmailType.ORDER_CONFIRMATION,
                "order-confirmation",
                "Arun Wholesale Mandi - Order Received (" + orderNumber + ")",
                vars,
                false,
                null
        );
    }

    public void queueOrderStatusUpdateEmail(
            User customer,
            Long orderId,
            String orderNumber,
            String orderStatus,
            String remarks
    ) {
        java.util.Map<String, Object> vars = new java.util.LinkedHashMap<>();
        vars.put("recipientName", customer.getFullName());
        vars.put("orderNumber", orderNumber);
        vars.put("orderStatus", orderStatus);
        vars.put("remarks", remarks != null ? remarks : "");
        vars.put("actionUrl", buildFrontendUrl("/orders/" + orderNumber + "/track"));

        outboxService.enqueueEmail(
                null,
                customer,
                customer.getEmail(),
                com.freshbulk.enums.EmailType.ORDER_STATUS_UPDATE,
                "order-status-update",
                "Arun Wholesale Mandi - Order " + orderNumber + " is " + orderStatus,
                vars,
                false,
                null
        );
    }

    public void queueOrderCancelledEmail(
            User customer,
            Long orderId,
            String orderNumber,
            String cancellationReason
    ) {
        outboxService.enqueueEmail(
                "ORDER_CANCELLED:" + orderId,
                customer,
                customer.getEmail(),
                com.freshbulk.enums.EmailType.ORDER_CANCELLED,
                "order-cancelled",
                "Arun Wholesale Mandi - Order Cancelled (" + orderNumber + ")",
                Map.of(
                        "recipientName", customer.getFullName(),
                        "orderNumber", orderNumber,
                        "cancellationReason", cancellationReason != null ? cancellationReason : "Cancelled",
                        "actionUrl", buildFrontendUrl("/orders/" + orderNumber)
                ),
                false,
                null
        );
    }

    public void queueSupplierOrderAssignedEmail(
            User supplierUser,
            Long fulfillmentId,
            String fulfillmentNumber,
            String orderNumber,
            String customerName,
            int itemCount,
            String subtotalAmountText
    ) {
        outboxService.enqueueEmail(
                "SUPPLIER_ORDER_ASSIGNED:" + fulfillmentId,
                supplierUser,
                supplierUser.getEmail(),
                com.freshbulk.enums.EmailType.SUPPLIER_ORDER_ASSIGNED,
                "supplier-order-assigned",
                "Arun Wholesale Mandi - New Wholesale Order (" + orderNumber + ")",
                Map.of(
                        "recipientName", supplierUser.getFullName(),
                        "fulfillmentNumber", fulfillmentNumber,
                        "orderNumber", orderNumber,
                        "customerName", customerName,
                        "itemCount", itemCount,
                        "subtotalAmount", subtotalAmountText,
                        "actionUrl", buildFrontendUrl("/supplier/orders/" + fulfillmentId)
                ),
                false,
                null
        );
    }

    public void queueErpNotification(
            User recipient,
            com.freshbulk.enums.EmailType emailType,
            String eventId,
            String subject,
            String summaryMessage,
            String referenceNumber,
            String statusLabel,
            String detailsText,
            String actionPath
    ) {
        if (recipient == null || recipient.getEmail() == null) {
            return;
        }
        Map<String, Object> vars = new java.util.LinkedHashMap<>();
        vars.put("recipientName", recipient.getFullName() != null ? recipient.getFullName() : "Partner");
        vars.put("summaryMessage", summaryMessage);
        vars.put("referenceNumber", referenceNumber);
        vars.put("statusLabel", statusLabel);
        vars.put("detailsText", detailsText != null ? detailsText : "");
        vars.put("actionUrl", actionPath != null ? buildFrontendUrl(actionPath) : buildFrontendUrl("/login"));

        outboxService.enqueueEmail(
                eventId,
                recipient,
                recipient.getEmail(),
                emailType,
                "erp-transaction",
                subject,
                vars,
                false,
                null
        );
    }

    private final com.freshbulk.config.MailConfig mailConfig;

    private String buildFrontendUrl(String path) {
        String base = mailConfig.getFrontendUrl() != null
                ? mailConfig.getFrontendUrl().replaceAll("/+$", "")
                : "http://localhost:5173";
        return base + path;
    }

    private String urlEncode(String value) {
        return java.net.URLEncoder.encode(value, java.nio.charset.StandardCharsets.UTF_8);
    }
}
