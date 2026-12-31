package com.freshbulk.service;

import com.freshbulk.entity.DeliveryPartnerDocument;
import com.freshbulk.entity.DeliveryPartnerProfile;
import com.freshbulk.entity.User;
import com.freshbulk.enums.EmailType;
import com.freshbulk.enums.NotificationType;
import com.freshbulk.enums.RoleName;
import com.freshbulk.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Dispatches in-app and Gmail SMTP notifications for KYC submissions, approvals,
 * rejections, replacement requests, and expiry warnings without exposing raw PII or attachments.
 */
@Service
@RequiredArgsConstructor
public class KycNotificationService {

    private final EmailNotificationService emailNotificationService;
    private final NotificationService notificationService;
    private final UserRepository userRepository;

    public void notifyKycSubmitted(DeliveryPartnerProfile partner) {
        User partnerUser = partner.getUser();
        notificationService.notifyUser(
                partnerUser,
                "KYC Documents Submitted",
                "Your delivery partner KYC documents have been submitted and queued for verification review.",
                NotificationType.KYC_UPDATE,
                "DELIVERY_PARTNER_KYC",
                partner.getId()
        );

        emailNotificationService.queueErpNotification(
                partnerUser,
                EmailType.KYC_SUBMITTED,
                "KYC-SUB-" + partner.getId() + "-" + System.currentTimeMillis() / 60000,
                "KYC Documents Submitted Successfully – Arun Wholesale Mandi",
                "Your KYC document submission has been received. Please allow our team time to review each document. Note that manual review confirms visual document legibility and is separate from government portal verification.",
                "Partner #" + partner.getId(),
                "PENDING_VERIFICATION",
                "Vehicle: " + partner.getVehicleType() + " (" + partner.getVehicleNumber() + ")",
                "/profile"
        );

        List<User> reviewers = userRepository.findActiveUsersByRoleNames(List.of(RoleName.ADMIN, RoleName.SUPER_ADMIN));
        for (User reviewer : reviewers) {
            notificationService.notifyUser(
                    reviewer,
                    "New Delivery Partner KYC Submission",
                    partnerUser.getFullName() + " submitted KYC documents for review.",
                    NotificationType.KYC_UPDATE,
                    "DELIVERY_PARTNER_KYC",
                    partner.getId()
            );
        }
    }

    public void notifyDocumentApproved(DeliveryPartnerDocument doc, boolean overallNowVerified) {
        DeliveryPartnerProfile partner = doc.getDeliveryPartner();
        User partnerUser = partner.getUser();
        String label = formatDocumentLabel(doc);

        notificationService.notifyUser(
                partnerUser,
                "KYC Document Approved: " + label,
                "Your " + label + " submission was approved by a FreshBulk reviewer.",
                NotificationType.KYC_UPDATE,
                "DELIVERY_PARTNER_DOCUMENT",
                doc.getId()
        );

        emailNotificationService.queueErpNotification(
                partnerUser,
                EmailType.KYC_DOCUMENT_APPROVED,
                "KYC-DOC-APP-" + doc.getId(),
                "KYC Document Approved (" + label + ") – Arun Wholesale Mandi",
                "Your submitted " + label + " has passed internal KYC review. Sign in to FreshBulk to view your current verification checklist.",
                label,
                "APPROVED",
                "Overall KYC Status updates automatically once all required documents are approved.",
                "/profile"
        );

        if (overallNowVerified) {
            notificationService.notifyUser(
                    partnerUser,
                    "KYC Verification Complete",
                    "All required delivery partner KYC documents are now verified.",
                    NotificationType.KYC_UPDATE,
                    "DELIVERY_PARTNER_KYC",
                    partner.getId()
            );
            emailNotificationService.queueErpNotification(
                    partnerUser,
                    EmailType.KYC_VERIFIED,
                    "KYC-VER-" + partner.getId(),
                    "Your KYC Documents Have Been Approved – Arun Wholesale Mandi",
                    "All required delivery partner identity, driving licence, and vehicle documents have been verified under Arun Wholesale Mandi policy.",
                    "Partner #" + partner.getId(),
                    "VERIFIED",
                    "You can view your complete KYC record inside My Profile.",
                    "/profile"
            );
        }
    }

    public void notifyDocumentRejectedOrReplacement(DeliveryPartnerDocument doc, boolean replacementRequested) {
        DeliveryPartnerProfile partner = doc.getDeliveryPartner();
        User partnerUser = partner.getUser();
        String label = formatDocumentLabel(doc);

        String title = replacementRequested
                ? "Document Replacement Required: " + label
                : "KYC Document Rejected: " + label;

        notificationService.notifyUser(
                partnerUser,
                title,
                "One of your submitted documents (" + label + ") requires attention. Open My Profile to review and upload a replacement.",
                NotificationType.KYC_UPDATE,
                "DELIVERY_PARTNER_DOCUMENT",
                doc.getId()
        );

        emailNotificationService.queueErpNotification(
                partnerUser,
                replacementRequested ? EmailType.KYC_REPLACEMENT_REQUIRED : EmailType.KYC_DOCUMENT_REJECTED,
                "KYC-DOC-REJ-" + doc.getId() + "-" + System.currentTimeMillis() / 1000,
                title + " – Arun Wholesale Mandi",
                "One of your submitted documents requires correction. Please sign in to your FreshBulk account to review the details and upload a replacement.",
                label,
                doc.getVerificationStatus().name(),
                "Sign in to My Profile for reviewer feedback.",
                "/profile"
        );
    }

    public void notifyExpiryWarningOrExpired(DeliveryPartnerDocument doc, int daysRemaining, boolean expired) {
        DeliveryPartnerProfile partner = doc.getDeliveryPartner();
        User partnerUser = partner.getUser();
        String label = formatDocumentLabel(doc);

        String title = expired
                ? "KYC Document Expired: " + label
                : "KYC Document Expiring in " + daysRemaining + " Day(s): " + label;

        String body = expired
                ? "Your " + label + " has expired. Please upload a renewed document in My Profile to maintain uninterrupted delivery eligibility."
                : "Your " + label + " will expire in " + daysRemaining + " day(s). Upload a renewed copy in My Profile before expiry.";

        notificationService.notifyUser(
                partnerUser,
                title,
                body,
                NotificationType.KYC_UPDATE,
                "DELIVERY_PARTNER_DOCUMENT",
                doc.getId()
        );

        emailNotificationService.queueErpNotification(
                partnerUser,
                expired ? EmailType.KYC_DOCUMENT_EXPIRED : EmailType.KYC_DOCUMENT_EXPIRING_SOON,
                "KYC-EXP-" + doc.getId() + "-" + (expired ? "EXP" : daysRemaining),
                title + " – Arun Wholesale Mandi",
                body,
                label,
                expired ? "EXPIRED" : "EXPIRING_SOON",
                "Expiry Date: " + doc.getExpiryDate(),
                "/profile"
        );
    }

    private String formatDocumentLabel(DeliveryPartnerDocument doc) {
        String typeLabel = doc.getDocumentType().name().replace('_', ' ');
        return doc.getDocumentSide() != null && doc.getDocumentSide().name().equals("SINGLE")
                ? typeLabel
                : typeLabel + " (" + doc.getDocumentSide().name() + ")";
    }
}
