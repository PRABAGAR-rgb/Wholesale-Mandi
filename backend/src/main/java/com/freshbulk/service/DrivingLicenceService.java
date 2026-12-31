package com.freshbulk.service;

import com.freshbulk.config.KycProperties;
import com.freshbulk.dto.kyc.KycDtos;
import com.freshbulk.entity.DeliveryPartnerProfile;
import com.freshbulk.entity.DrivingLicenceDetails;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.repository.DeliveryPartnerProfileRepository;
import com.freshbulk.repository.DrivingLicenceDetailsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DrivingLicenceService {

    private final DeliveryPartnerProfileRepository partnerRepository;
    private final DrivingLicenceDetailsRepository licenceRepository;
    private final SensitiveDataEncryptionService encryptionService;
    private final KycProperties kycProperties;

    @Transactional
    public KycDtos.DrivingLicenceDto upsertForUser(Long userId, KycDtos.DrivingLicenceUpdateRequest req) {
        DeliveryPartnerProfile partner = partnerRepository.findByUserId(userId)
                .orElseThrow(() -> new BadRequestException("Only delivery partners can register driving licence details."));

        if (req.getIssueDate() == null || req.getExpiryDate() == null) {
            throw new BadRequestException("Issue date and expiry date are both required.");
        }
        if (!req.getExpiryDate().isAfter(req.getIssueDate())) {
            throw new BadRequestException("Driving licence expiry date must be after the issue date.");
        }
        LocalDate today = LocalDate.now(ZoneId.of(kycProperties.getBusinessTimezone()));
        if (req.getIssueDate().isAfter(today)) {
            throw new BadRequestException("Driving licence issue date cannot be in the future.");
        }
        if (req.getAuthorizedVehicleClasses() == null || req.getAuthorizedVehicleClasses().isEmpty()) {
            throw new BadRequestException("Select at least one authorized vehicle class from your licence record.");
        }

        List<String> normalizedClasses = req.getAuthorizedVehicleClasses().stream()
                .map(c -> c == null ? "" : c.trim().toUpperCase())
                .filter(c -> !c.isBlank())
                .distinct()
                .toList();
        if (normalizedClasses.isEmpty()) {
            throw new BadRequestException("Authorized vehicle classes must not be blank.");
        }

        String normalizedLicence = req.getLicenceNumber().trim().toUpperCase();
        DrivingLicenceDetails details = licenceRepository.findByDeliveryPartnerId(partner.getId())
                .orElseGet(DrivingLicenceDetails::new);
        details.setDeliveryPartner(partner);
        details.setHolderName(req.getHolderName().trim());
        details.setEncryptedLicenceNumber(encryptionService.encryptString(normalizedLicence));
        details.setMaskedLicenceNumber(encryptionService.maskIdentifier(normalizedLicence));
        details.setIssuingAuthority(req.getIssuingAuthority().trim());
        details.setIssuingState(req.getIssuingState().trim());
        details.setIssueDate(req.getIssueDate());
        details.setExpiryDate(req.getExpiryDate());
        details.setAuthorizedVehicleClasses(String.join(",", normalizedClasses));
        details = licenceRepository.save(details);

        return toDto(details);
    }

    @Transactional(readOnly = true)
    public KycDtos.DrivingLicenceDto getForPartner(Long partnerId) {
        return licenceRepository.findByDeliveryPartnerId(partnerId)
                .map(this::toDto)
                .orElse(null);
    }

    public KycDtos.DrivingLicenceDto toDto(DrivingLicenceDetails details) {
        if (details == null) {
            return null;
        }
        ExpiryEvaluation expiry = evaluateExpiry(details.getExpiryDate());
        List<String> classes = details.getAuthorizedVehicleClasses() != null
                ? Arrays.stream(details.getAuthorizedVehicleClasses().split(","))
                        .map(String::trim)
                        .filter(s -> !s.isBlank())
                        .toList()
                : List.of();
        return KycDtos.DrivingLicenceDto.builder()
                .holderName(details.getHolderName())
                .maskedLicenceNumber(details.getMaskedLicenceNumber())
                .issuingAuthority(details.getIssuingAuthority())
                .issuingState(details.getIssuingState())
                .issueDate(details.getIssueDate())
                .expiryDate(details.getExpiryDate())
                .authorizedVehicleClasses(classes)
                .expiryWarningLevel(expiry.level())
                .daysUntilExpiry(expiry.daysRemaining())
                .updatedAt(details.getUpdatedAt())
                .build();
    }

    public ExpiryEvaluation evaluateExpiry(LocalDate expiryDate) {
        if (expiryDate == null) {
            return new ExpiryEvaluation("NONE", null);
        }
        LocalDate today = LocalDate.now(ZoneId.of(kycProperties.getBusinessTimezone()));
        int days = (int) ChronoUnit.DAYS.between(today, expiryDate);
        if (days < 0) {
            return new ExpiryEvaluation("EXPIRED", days);
        }
        if (days <= 7) {
            return new ExpiryEvaluation("EXPIRING_7", days);
        }
        if (days <= 15) {
            return new ExpiryEvaluation("EXPIRING_15", days);
        }
        if (days <= 30) {
            return new ExpiryEvaluation("EXPIRING_30", days);
        }
        return new ExpiryEvaluation("NONE", days);
    }

    public record ExpiryEvaluation(String level, Integer daysRemaining) {
    }
}
