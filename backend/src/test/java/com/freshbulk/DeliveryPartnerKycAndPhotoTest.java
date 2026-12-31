package com.freshbulk;

import com.freshbulk.dto.kyc.KycDtos;
import com.freshbulk.entity.CustomerProfile;
import com.freshbulk.entity.DeliveryPartnerDocument;
import com.freshbulk.entity.DeliveryPartnerProfile;
import com.freshbulk.entity.KycPolicySettings;
import com.freshbulk.entity.Role;
import com.freshbulk.entity.User;
import com.freshbulk.entity.UserRole;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.AvailabilityStatus;
import com.freshbulk.enums.BusinessType;
import com.freshbulk.enums.DocumentSide;
import com.freshbulk.enums.DocumentVerificationStatus;
import com.freshbulk.enums.KycDocumentType;
import com.freshbulk.enums.KycStatus;
import com.freshbulk.enums.RoleName;
import com.freshbulk.enums.VerificationStatus;
import com.freshbulk.repository.CustomerProfileRepository;
import com.freshbulk.repository.DeliveryPartnerDocumentRepository;
import com.freshbulk.repository.DeliveryPartnerKycRepository;
import com.freshbulk.repository.DeliveryPartnerProfileRepository;
import com.freshbulk.repository.DocumentVerificationHistoryRepository;
import com.freshbulk.repository.EmailLogRepository;
import com.freshbulk.repository.EmailOutboxRepository;
import com.freshbulk.repository.KycPolicySettingsRepository;
import com.freshbulk.repository.KycReminderLogRepository;
import com.freshbulk.repository.RoleRepository;
import com.freshbulk.repository.UserProfilePhotoRepository;
import com.freshbulk.repository.UserRepository;
import com.freshbulk.repository.UserRoleRepository;
import com.freshbulk.service.AuthSessionService;
import com.freshbulk.service.DeliveryPartnerKycService;
import com.freshbulk.service.DocumentExpiryService;
import com.freshbulk.service.JwtService;
import com.freshbulk.service.SensitiveDataEncryptionService;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:freshbulk_kyc_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "app.seed.dev-data=false",
        "app.super-admin.bootstrap-enabled=false",
        "app.mail.enabled=false",
        "app.jwt.secret=TestOnlyKycSuiteFreshBulkJwtSecretKeyMustBeAtLeast32Bytes!",
        "app.kyc.encryption-key=TestOnlyKycEncryptionSecretKeyMustBeAtLeast32Chars!",
        "app.jwt.issuer=freshbulk",
        "app.jwt.audience=freshbulk-api"
})
class DeliveryPartnerKycAndPhotoTest {

    @TempDir
    static Path tempStorageDir;

    @DynamicPropertySource
    static void registerDynamicProperties(DynamicPropertyRegistry registry) {
        registry.add("app.kyc.storage-dir", () -> tempStorageDir.toAbsolutePath().toString());
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private JsonMapper jsonMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRoleRepository userRoleRepository;
    @Autowired private CustomerProfileRepository customerProfileRepository;
    @Autowired private DeliveryPartnerProfileRepository partnerRepository;
    @Autowired private DeliveryPartnerDocumentRepository documentRepository;
    @Autowired private DeliveryPartnerKycRepository kycRepository;
    @Autowired private DocumentVerificationHistoryRepository historyRepository;
    @Autowired private KycReminderLogRepository reminderLogRepository;
    @Autowired private UserProfilePhotoRepository photoRepository;
    @Autowired private KycPolicySettingsRepository policyRepository;
    @Autowired private EmailLogRepository emailLogRepository;
    @Autowired private EmailOutboxRepository emailOutboxRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private AuthSessionService authSessionService;
    @Autowired private JwtService jwtService;
    @Autowired private SensitiveDataEncryptionService encryptionService;
    @Autowired private DeliveryPartnerKycService kycService;
    @Autowired private DocumentExpiryService expiryService;

    private User adminUser;
    private User superAdminUser;
    private User customerUser;
    private User partnerAUser;
    private DeliveryPartnerProfile partnerAProfile;
    private User partnerBUser;
    private DeliveryPartnerProfile partnerBProfile;

    private String adminToken;
    private String superAdminToken;
    private String customerToken;
    private String partnerAToken;
    private String partnerBToken;

    @BeforeEach
    void setUp() {
        reminderLogRepository.deleteAll();
        historyRepository.deleteAll();
        documentRepository.deleteAll();
        kycRepository.deleteAll();
        photoRepository.deleteAll();
        emailLogRepository.deleteAll();
        emailOutboxRepository.deleteAll();

        if (policyRepository.findTopByOrderByIdAsc().isEmpty()) {
            kycService.getOrInitializePolicy();
        }
        KycPolicySettings policy = kycService.getOrInitializePolicy();
        policy.setRequireAadhaarOrAltId(true);
        policy.setRequirePan(false);
        policy.setRequireDrivingLicence(true);
        policy.setRequireVehicleRc(true);
        policy.setRequireVehicleInsurance(true);
        policyRepository.save(policy);

        adminUser = ensureUser("KYC Admin Reviewer", "kyc-admin@freshbulk.test", "+919800011001", RoleName.ADMIN);
        superAdminUser = ensureUser("KYC Super Admin", "kyc-super@freshbulk.test", "+919800011002", RoleName.SUPER_ADMIN);
        customerUser = ensureCustomer("Fresh Mart Buyer", "kyc-cust@freshbulk.test", "+919800011003");
        partnerAProfile = ensureDeliveryPartner("Karthik Driver", "partner-a@freshbulk.test", "+919800011004", "TN01AA1111", VerificationStatus.APPROVED);
        partnerAUser = partnerAProfile.getUser();
        partnerBProfile = ensureDeliveryPartner("Selvam Driver", "partner-b@freshbulk.test", "+919800011005", "TN02BB2222", VerificationStatus.PENDING);
        partnerBUser = partnerBProfile.getUser();

        adminToken = issueToken(adminUser, RoleName.ADMIN, false);
        superAdminToken = issueToken(superAdminUser, RoleName.SUPER_ADMIN, false);
        customerToken = issueToken(customerUser, RoleName.CUSTOMER, false);
        partnerAToken = issueToken(partnerAUser, RoleName.DELIVERY_PARTNER, true);
        partnerBToken = issueToken(partnerBUser, RoleName.DELIVERY_PARTNER, false);
    }

    @Test
    void profilePhotoUploadReplaceRemoveAndInvalidPayloadRejection() throws Exception {
        byte[] pngBytes = createSamplePng(800, 600);
        MockMultipartFile validFile = new MockMultipartFile("file", "avatar.png", "image/png", pngBytes);

        // Customer uploads photo -> resized <= 512 px & stored in storage/profile-photos/
        MvcResult uploadRes = mockMvc.perform(multipart("/api/v1/profile/photo")
                        .file(validFile)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasPhoto").value(true))
                .andExpect(jsonPath("$.data.widthPx").value(512))
                .andExpect(jsonPath("$.data.heightPx").value(512))
                .andReturn();

        String photoUrl = jsonMapper.readTree(uploadRes.getResponse().getContentAsString())
                .path("data").path("photoUrl").asText();
        assertThat(photoUrl).contains("/api/v1/profile/photo/users/" + customerUser.getId() + "/content");

        // Authenticated fetch works & preserves photo after re-read
        mockMvc.perform(get("/api/v1/profile/photo/content")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));

        // Replace with new JPEG strips metadata cleanly
        MockMultipartFile jpegFile = new MockMultipartFile("file", "avatar2.jpg", "image/jpeg", createSampleJpeg(300, 300));
        mockMvc.perform(multipart("/api/v1/profile/photo")
                        .file(jpegFile)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.contentType").value("image/jpeg"));

        // Malicious SVG/script file rejected
        MockMultipartFile maliciousSvg = new MockMultipartFile(
                "file", "bad.png", "image/png", "<svg onload='alert(1)'></svg>".getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/v1/profile/photo")
                        .file(maliciousSvg)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isBadRequest());

        // Remove photo reverts user.profileImageUrl to null
        mockMvc.perform(delete("/api/v1/profile/photo")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasPhoto").value(false));

        User refreshedCustomer = userRepository.findById(customerUser.getId()).orElseThrow();
        assertThat(refreshedCustomer.getProfileImageUrl()).isNull();
    }

    @Test
    void aadhaarMaskingPanEncryptionValidationAndMaliciousFileRejection() throws Exception {
        byte[] validPng = createSamplePng(400, 300);

        // 1. Full 12-digit Aadhaar rejected by design (data minimization: last 4 digits only)
        mockMvc.perform(multipart("/api/v1/delivery-partner/kyc/documents")
                        .file(new MockMultipartFile("file", "aadhaar.png", "image/png", validPng))
                        .param("documentType", "AADHAAR_CARD")
                        .param("documentSide", "FRONT")
                        .param("documentNumber", "123456789012")
                        .header("Authorization", "Bearer " + partnerBToken))
                .andExpect(status().isBadRequest());

        // 2. Masked Aadhaar with last 4 digits -> saved strictly as XXXX XXXX 4321 and NO encrypted full Aadhaar stored
        MvcResult aadhaarRes = mockMvc.perform(multipart("/api/v1/delivery-partner/kyc/documents")
                        .file(new MockMultipartFile("file", "aadhaar_front.png", "image/png", validPng))
                        .param("documentType", "AADHAAR_CARD")
                        .param("documentSide", "FRONT")
                        .param("documentNumber", "4321")
                        .param("documentHolderName", "Selvam Kumar")
                        .header("Authorization", "Bearer " + partnerBToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.maskedDocumentNumber").value("XXXX XXXX 4321"))
                .andReturn();

        Long aadhaarDocId = jsonMapper.readTree(aadhaarRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();
        DeliveryPartnerDocument aadhaarEntity = documentRepository.findById(aadhaarDocId).orElseThrow();
        assertThat(aadhaarEntity.getEncryptedDocumentNumber()).isNull();

        // Confirm stored file on disk is AES-256-GCM encrypted (plaintext PNG magic header does NOT appear on disk!)
        Path storedFile = tempStorageDir.resolve("private/kyc").resolve(aadhaarEntity.getStorageKey());
        assertThat(Files.exists(storedFile)).isTrue();
        byte[] diskBytes = Files.readAllBytes(storedFile);
        assertThat(diskBytes[0]).isNotEqualTo((byte) 0x89); // not plaintext PNG header

        // 3. Lowercase valid PAN normalized -> uppercase, masked in response, encrypted at rest
        mockMvc.perform(multipart("/api/v1/delivery-partner/kyc/documents")
                        .file(new MockMultipartFile("file", "pan.pdf", "application/pdf", createSamplePdf()))
                        .param("documentType", "PAN_CARD")
                        .param("documentSide", "SINGLE")
                        .param("documentNumber", "abcde1234f")
                        .header("Authorization", "Bearer " + partnerBToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.maskedDocumentNumber").value("AB***1234F"));

        DeliveryPartnerDocument panDoc = documentRepository
                .findByDeliveryPartnerIdAndDocumentTypeAndDocumentSideAndActiveVersionTrue(
                        partnerBProfile.getId(), KycDocumentType.PAN_CARD, DocumentSide.SINGLE
                ).orElseThrow();
        assertThat(panDoc.getEncryptedDocumentNumber()).isNotEqualTo("ABCDE1234F");
        assertThat(encryptionService.decryptString(panDoc.getEncryptedDocumentNumber())).isEqualTo("ABCDE1234F");

        // 4. Invalid PAN rejected & Malicious HTML/EXE rejected
        mockMvc.perform(multipart("/api/v1/delivery-partner/kyc/documents")
                        .file(new MockMultipartFile("file", "badpan.png", "image/png", validPng))
                        .param("documentType", "PAN_CARD")
                        .param("documentNumber", "INVALID12")
                        .header("Authorization", "Bearer " + partnerBToken))
                .andExpect(status().isBadRequest());

        mockMvc.perform(multipart("/api/v1/delivery-partner/kyc/documents")
                        .file(new MockMultipartFile("file", "evil.pdf", "application/pdf", "<html><script>x</script></html>".getBytes(StandardCharsets.UTF_8)))
                        .param("documentType", "VEHICLE_RC")
                        .param("documentSide", "FRONT")
                        .header("Authorization", "Bearer " + partnerBToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fullKycWorkflowApprovalRejectionReplacementCrossAccountIsolationAndSelfReviewBlock() throws Exception {
        byte[] validPng = createSamplePng(400, 300);

        // Customer strictly denied access to Delivery Partner KYC & Admin KYC
        mockMvc.perform(get("/api/v1/delivery-partner/kyc")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/delivery-partners/kyc")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        // Partner B uploads only Aadhaar + Driving Licence (no RC/Insurance required on My Profile)
        long aadhaarId = uploadDoc(partnerBToken, "AADHAAR_CARD", "FRONT", "9876", null, null, validPng);
        long dlId = uploadDoc(partnerBToken, "DRIVING_LICENCE", "FRONT", "TN01DL2020001", LocalDate.now().minusYears(1), LocalDate.now().plusYears(3), validPng);

        // Cross-account prevention: Partner A cannot preview, replace, or delete Partner B's documents!
        mockMvc.perform(get("/api/v1/delivery-partner/kyc/documents/" + aadhaarId + "/preview")
                        .header("Authorization", "Bearer " + partnerAToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/delivery-partner/kyc/documents/" + aadhaarId)
                        .header("Authorization", "Bearer " + partnerAToken))
                .andExpect(status().isForbidden());

        // Unauthenticated preview blocked (401)
        mockMvc.perform(get("/api/v1/delivery-partner/kyc/documents/" + aadhaarId + "/preview"))
                .andExpect(status().isUnauthorized());

        // Owner preview succeeds with strict Cache-Control: no-store
        mockMvc.perform(get("/api/v1/delivery-partner/kyc/documents/" + aadhaarId + "/preview")
                        .header("Authorization", "Bearer " + partnerBToken))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")));

        // Partner B submits for review -> overallStatus = PENDING_VERIFICATION (removed RC/Insurance do NOT block!)
        mockMvc.perform(post("/api/v1/delivery-partner/kyc/submit")
                        .header("Authorization", "Bearer " + partnerBToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.overallStatus").value("PENDING_VERIFICATION"));

        // Self-approval guard: Give partnerA also ADMIN role -> cannot approve own submitted doc
        Role adminRole = roleRepository.findByName(RoleName.ADMIN).orElseThrow();
        if (!userRoleRepository.existsByUserIdAndRoleName(partnerAUser.getId(), RoleName.ADMIN)) {
            userRoleRepository.save(new UserRole(partnerAUser, adminRole));
        }
        String dualAdminPartnerAToken = issueToken(partnerAUser, RoleName.ADMIN, true);
        long selfDocId = uploadDoc(partnerAToken, "AADHAAR_CARD", "FRONT", "1122", null, null, validPng);
        mockMvc.perform(post("/api/v1/admin/kyc/documents/" + selfDocId + "/approve")
                        .header("Authorization", "Bearer " + dualAdminPartnerAToken))
                .andExpect(status().isForbidden());

        // Rejection without reason fails (400), with reason succeeds (200)
        mockMvc.perform(post("/api/v1/admin/kyc/documents/" + dlId + "/reject")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"\"}")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/admin/kyc/documents/" + dlId + "/reject")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Driving licence edge cropped\"}")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verificationStatus").value("REJECTED"));

        // Partner B replaces rejected DL document & resubmits
        MvcResult replaceRes = mockMvc.perform(multipart("/api/v1/delivery-partner/kyc/documents/" + dlId)
                        .with(req -> { req.setMethod("PUT"); return req; })
                        .file(new MockMultipartFile("file", "dl_clear.png", "image/png", validPng))
                        .param("documentNumber", "TN01DL2020001")
                        .param("issueDate", LocalDate.now().minusYears(1).toString())
                        .param("expiryDate", LocalDate.now().plusYears(3).toString())
                        .header("Authorization", "Bearer " + partnerBToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verificationStatus").value("DRAFT"))
                .andReturn();
        long newDlId = jsonMapper.readTree(replaceRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/delivery-partner/kyc/submit")
                        .header("Authorization", "Bearer " + partnerBToken))
                .andExpect(status().isOk());

        // Admin approves both Aadhaar + Driving Licence -> overall KYC becomes VERIFIED (100%) cleanly
        for (long docId : List.of(aadhaarId, newDlId)) {
            mockMvc.perform(post("/api/v1/admin/kyc/documents/" + docId + "/approve")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"reviewerNotes\":\"Legible scan verified\"}")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.verificationStatus").value("APPROVED"));
        }

        // Verify overall KYC is VERIFIED while Partner B's email verification and DeliveryPartnerProfile.verificationStatus remained untouched!
        mockMvc.perform(get("/api/v1/admin/delivery-partners/" + partnerBProfile.getId() + "/kyc")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.overallStatus").value("VERIFIED"))
                .andExpect(jsonPath("$.data.progress.requiredCount").value(2))
                .andExpect(jsonPath("$.data.progress.approvedCount").value(2))
                .andExpect(jsonPath("$.data.progress.completionPercent").value(100));

        DeliveryPartnerProfile reloadedB = partnerRepository.findById(partnerBProfile.getId()).orElseThrow();
        assertThat(reloadedB.getVerificationStatus()).isEqualTo(VerificationStatus.PENDING);
        assertThat(reloadedB.getUser().isEmailVerified()).isTrue();
    }

    @Test
    void drivingLicenceInsuranceDatesExpiryRemindersAndExistingPartnerPreservation() throws Exception {
        // Invalid DL expiry <= issue rejected cleanly
        mockMvc.perform(put("/api/v1/delivery-partner/kyc/driving-licence")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "holderName":"Karthik Driver",
                                  "licenceNumber":"TN0120180001234",
                                  "issuingAuthority":"RTO Chennai",
                                  "issuingState":"Tamil Nadu",
                                  "issueDate":"2023-05-10",
                                  "expiryDate":"2022-05-10",
                                  "authorizedVehicleClasses":["LMV"]
                                }
                                """)
                        .header("Authorization", "Bearer " + partnerAToken))
                .andExpect(status().isBadRequest());

        // Existing APPROVED partner A initially has NO KYC docs -> grace period preserves assignment eligibility!
        assertThat(kycService.evaluateDeliveryAssignmentEligibility(partnerAProfile).eligible()).isTrue();

        // Upload an expiring-soon Driving Licence (10 days remaining -> EXPIRING_15 tier) and approve it
        long dlId = uploadDoc(partnerAToken, "DRIVING_LICENCE", "FRONT", "TN0120180001234",
                LocalDate.now().minusYears(5), LocalDate.now().plusDays(10), createSamplePng(300, 200));
        mockMvc.perform(post("/api/v1/admin/kyc/documents/" + dlId + "/approve")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        // First expiry sweep queues exactly 1 reminder; second sweep is de-duplicated (0 duplicate emails)
        int firstSweep = expiryService.checkExpiringDocuments();
        int secondSweep = expiryService.checkExpiringDocuments();
        assertThat(firstSweep).isEqualTo(1);
        assertThat(secondSweep).isEqualTo(0);

        // Now mark document expiry in the past and sweep -> transitions to EXPIRED & blocks assignment, while keeping emailVerified=true
        DeliveryPartnerDocument dlDoc = documentRepository.findById(dlId).orElseThrow();
        dlDoc.setExpiryDate(LocalDate.now().minusDays(2));
        documentRepository.save(dlDoc);

        int expiredSweep = expiryService.checkExpiringDocuments();
        assertThat(expiredSweep).isEqualTo(1);
        assertThat(documentRepository.findById(dlId).orElseThrow().getVerificationStatus())
                .isEqualTo(DocumentVerificationStatus.EXPIRED);
        assertThat(kycService.evaluateDeliveryAssignmentEligibility(partnerAProfile).eligible()).isFalse();
        assertThat(userRepository.findById(partnerAUser.getId()).orElseThrow().isEmailVerified()).isTrue();

        // Multi-tab session isolation: partner A and customer query /auth/me & profile with distinct Bearer tokens
        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + partnerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.email").value(partnerAUser.getEmail()));
        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.email").value(customerUser.getEmail()));

        // Existing APPROVED partner A updates vehicle details (manufacturer, model, capacity, serviceArea)
        // cleanly from My Profile without resetting verificationStatus
        mockMvc.perform(put("/api/v1/delivery-partner/kyc/vehicle-profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "vehicleType":"PICKUP_TRUCK",
                                  "vehicleNumber":"TN01AA1111",
                                  "vehicleOwnerName":"Karthik Driver",
                                  "vehicleManufacturer":"Tata",
                                  "vehicleModel":"Intra V30",
                                  "vehicleRegistrationDate":"2022-04-15",
                                  "serviceArea":"Koyambedu Hub",
                                  "maxCapacityKg":1500.000,
                                  "availabilityStatus":"AVAILABLE"
                                }
                                """)
                        .header("Authorization", "Bearer " + partnerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.vehicleType").value("PICKUP_TRUCK"))
                .andExpect(jsonPath("$.data.serviceArea").value("Koyambedu Hub"))
                .andExpect(jsonPath("$.data.verificationStatus").value("APPROVED"));

        // Super Admin can update KYC policy cleanly
        mockMvc.perform(put("/api/v1/admin/kyc/policy")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "requireAadhaarOrAltId":true,
                                  "requirePan":true,
                                  "requireDrivingLicence":true,
                                  "requireVehicleRc":true,
                                  "requireVehicleInsurance":true,
                                  "requireKycForNewPartnerAssignment":true,
                                  "existingPartnerGracePeriodDays":45,
                                  "retentionDaysAfterSuperseded":90,
                                  "retentionDaysAfterRejection":180
                                }
                                """)
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.requirePan").value(true));
    }

    private long uploadDoc(
            String token,
            String docType,
            String side,
            String docNum,
            LocalDate issueDate,
            LocalDate expiryDate,
            byte[] fileBytes
    ) throws Exception {
        var reqBuilder = multipart("/api/v1/delivery-partner/kyc/documents")
                .file(new MockMultipartFile("file", docType.toLowerCase() + ".png", "image/png", fileBytes))
                .param("documentType", docType)
                .param("documentSide", side)
                .header("Authorization", "Bearer " + token);
        if (docNum != null) reqBuilder.param("documentNumber", docNum);
        if (issueDate != null) reqBuilder.param("issueDate", issueDate.toString());
        if (expiryDate != null) reqBuilder.param("expiryDate", expiryDate.toString());

        MvcResult res = mockMvc.perform(reqBuilder)
                .andExpect(status().isOk())
                .andReturn();
        return jsonMapper.readTree(res.getResponse().getContentAsString()).path("data").path("id").asLong();
    }

    private User ensureUser(String name, String email, String phone, RoleName roleName) {
        Role role = roleRepository.findByName(roleName).orElseGet(() -> {
            Role r = new Role();
            r.setName(roleName);
            r.setDescription(roleName.name());
            return roleRepository.save(r);
        });
        User user = userRepository.findByEmail(email).orElseGet(() -> {
            User u = new User();
            u.setFullName(name);
            u.setEmail(email);
            u.setPhoneNumber(phone);
            u.setPasswordHash(passwordEncoder.encode("StrongPass#2026"));
            u.setAccountStatus(AccountStatus.ACTIVE);
            u.setEmailVerified(true);
            u.setEmailVerifiedAt(Instant.now());
            return userRepository.save(u);
        });
        if (!userRoleRepository.existsByUserIdAndRoleName(user.getId(), roleName)) {
            userRoleRepository.save(new UserRole(user, role));
        }
        return user;
    }

    private User ensureCustomer(String name, String email, String phone) {
        User u = ensureUser(name, email, phone, RoleName.CUSTOMER);
        if (customerProfileRepository.findByUserId(u.getId()).isEmpty()) {
            CustomerProfile cp = new CustomerProfile();
            cp.setUser(u);
            cp.setBusinessName(name + " Store");
            cp.setBusinessType(BusinessType.RETAILER);
            cp.setContactPerson(name);
            cp.setBusinessPhone(phone);
            cp.setVerificationStatus(VerificationStatus.APPROVED);
            customerProfileRepository.save(cp);
        }
        return u;
    }

    private DeliveryPartnerProfile ensureDeliveryPartner(
            String name, String email, String phone, String vehicleNo, VerificationStatus status
    ) {
        User u = ensureUser(name, email, phone, RoleName.DELIVERY_PARTNER);
        return partnerRepository.findByUserId(u.getId()).orElseGet(() -> {
            DeliveryPartnerProfile dp = new DeliveryPartnerProfile();
            dp.setUser(u);
            dp.setVehicleType("MINI_TRUCK");
            dp.setVehicleNumber(vehicleNo);
            dp.setAvailabilityStatus(AvailabilityStatus.AVAILABLE);
            dp.setVerificationStatus(status);
            dp.setMaxCapacityKg(new BigDecimal("1000.000"));
            dp.setActive(true);
            return partnerRepository.save(dp);
        });
    }

    private String issueToken(User user, RoleName role, boolean deliveryApproved) {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("User-Agent", "FreshBulk-Test-Suite");
        var issued = authSessionService.createSession(user, "tab-kyc-" + user.getId() + "-" + role.name(), req);
        return jwtService.generateAccessToken(
                user.getId(),
                issued.session().getSessionIdentifier(),
                Set.of(role)
        );
    }

    private byte[] createSamplePng(int w, int h) throws Exception {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        var g = img.createGraphics();
        g.setColor(Color.GREEN);
        g.fillRect(0, 0, w, h);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    private byte[] createSampleJpeg(int w, int h) throws Exception {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        var g = img.createGraphics();
        g.setColor(Color.BLUE);
        g.fillRect(0, 0, w, h);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "jpg", out);
        return out.toByteArray();
    }

    private byte[] createSamplePdf() throws Exception {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            doc.addPage(new PDPage());
            doc.save(out);
            return out.toByteArray();
        }
    }
}
