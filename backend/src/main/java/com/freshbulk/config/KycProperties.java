package com.freshbulk.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "app.kyc")
public class KycProperties {

    private String storageDir = "./storage";

    private long maxProfilePhotoBytes = 5_242_880L;

    private long maxDocumentBytes = 10_485_760L;

    private int profilePhotoTargetPixels = 512;

    private String encryptionKey = "";

    private String businessTimezone = "Asia/Kolkata";

    private List<Integer> expiryWarningDays = List.of(30, 15, 7);

    private String expiryCheckCron = "0 30 1 * * *";

    private boolean requireKycForNewPartnerAssignment = true;

    private int existingPartnerGracePeriodDays = 30;

    private int retentionDaysAfterSuperseded = 90;

    private int retentionDaysAfterRejection = 180;

    private String privacyNotice = "Identity, driving licence, and vehicle documents are collected strictly for wholesale delivery partner onboarding, road-safety compliance, tax reporting (where applicable), and shipment security. Only the uploading partner and authorized FreshBulk KYC reviewers can inspect private records, which are encrypted at rest and retained only for active tenure plus statutory retention limits.";
}
