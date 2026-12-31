package com.freshbulk.service;

import com.freshbulk.config.KycProperties;
import com.freshbulk.dto.kyc.KycDtos;
import com.freshbulk.entity.DeliveryPartnerProfile;
import com.freshbulk.entity.VehicleInsuranceDetails;
import com.freshbulk.enums.VehicleType;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.repository.DeliveryPartnerProfileRepository;
import com.freshbulk.repository.VehicleInsuranceDetailsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class VehicleDocumentService {

    private final DeliveryPartnerProfileRepository partnerRepository;
    private final VehicleInsuranceDetailsRepository insuranceRepository;
    private final SensitiveDataEncryptionService encryptionService;
    private final KycProperties kycProperties;

    @Transactional
    public KycDtos.VehicleProfileExtendedDto updateVehicleProfileForUser(
            Long userId,
            KycDtos.VehicleProfileUpdateRequest req
    ) {
        DeliveryPartnerProfile partner = partnerRepository.findByUserId(userId)
                .orElseThrow(() -> new BadRequestException("Delivery partner profile not found."));

        try {
            VehicleType.valueOf(req.getVehicleType().trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Unsupported vehicle type: " + req.getVehicleType());
        }

        // Preserve existing partner verificationStatus and availabilityStatus untouched!
        partner.setVehicleType(req.getVehicleType().trim().toUpperCase(Locale.ROOT));
        partner.setVehicleNumber(req.getVehicleNumber().trim().toUpperCase(Locale.ROOT));
        partner.setVehicleOwnerName(StringUtils.hasText(req.getVehicleOwnerName()) ? req.getVehicleOwnerName().trim() : null);
        partner.setVehicleManufacturer(StringUtils.hasText(req.getVehicleManufacturer()) ? req.getVehicleManufacturer().trim() : null);
        partner.setVehicleModel(StringUtils.hasText(req.getVehicleModel()) ? req.getVehicleModel().trim() : null);
        partner.setVehicleRegistrationDate(req.getVehicleRegistrationDate());
        if (req.getServiceArea() != null) {
            partner.setServiceArea(StringUtils.hasText(req.getServiceArea()) ? req.getServiceArea().trim() : null);
        }
        if (req.getMaxCapacityKg() != null) {
            partner.setMaxCapacityKg(req.getMaxCapacityKg());
        }
        if (req.getAvailabilityStatus() != null) {
            partner.setAvailabilityStatus(req.getAvailabilityStatus());
        }

        partner = partnerRepository.save(partner);
        return toVehicleProfileDto(partner);
    }

    @Transactional
    public KycDtos.VehicleInsuranceDto upsertInsuranceForUser(
            Long userId,
            KycDtos.VehicleInsuranceUpdateRequest req
    ) {
        DeliveryPartnerProfile partner = partnerRepository.findByUserId(userId)
                .orElseThrow(() -> new BadRequestException("Delivery partner profile not found."));

        if (!req.getPolicyExpiryDate().isAfter(req.getPolicyStartDate())) {
            throw new BadRequestException("Insurance policy expiry date must be after start date.");
        }

        String rawPolicy = req.getPolicyNumber().trim().toUpperCase(Locale.ROOT);
        VehicleInsuranceDetails details = insuranceRepository.findByDeliveryPartnerId(partner.getId())
                .orElseGet(VehicleInsuranceDetails::new);
        details.setDeliveryPartner(partner);
        details.setInsuranceProvider(req.getInsuranceProvider().trim());
        details.setEncryptedPolicyNumber(encryptionService.encryptString(rawPolicy));
        details.setMaskedPolicyNumber(encryptionService.maskIdentifier(rawPolicy));
        details.setPolicyStartDate(req.getPolicyStartDate());
        details.setPolicyExpiryDate(req.getPolicyExpiryDate());

        details = insuranceRepository.save(details);
        return toInsuranceDto(details);
    }

    @Transactional(readOnly = true)
    public KycDtos.VehicleInsuranceDto getInsuranceForPartner(Long partnerId) {
        return insuranceRepository.findByDeliveryPartnerId(partnerId)
                .map(this::toInsuranceDto)
                .orElse(KycDtos.VehicleInsuranceDto.builder().coverageStatus("NOT_SUBMITTED").build());
    }

    public KycDtos.VehicleProfileExtendedDto toVehicleProfileDto(DeliveryPartnerProfile partner) {
        return KycDtos.VehicleProfileExtendedDto.builder()
                .deliveryPartnerId(partner.getId())
                .vehicleType(partner.getVehicleType())
                .vehicleNumber(partner.getVehicleNumber())
                .vehicleOwnerName(partner.getVehicleOwnerName())
                .vehicleManufacturer(partner.getVehicleManufacturer())
                .vehicleModel(partner.getVehicleModel())
                .vehicleRegistrationDate(partner.getVehicleRegistrationDate())
                .verificationStatus(partner.getVerificationStatus())
                .availabilityStatus(partner.getAvailabilityStatus())
                .serviceArea(partner.getServiceArea())
                .maxCapacityKg(partner.getMaxCapacityKg())
                .build();
    }

    public KycDtos.VehicleInsuranceDto toInsuranceDto(VehicleInsuranceDetails details) {
        if (details == null) {
            return KycDtos.VehicleInsuranceDto.builder().coverageStatus("NOT_SUBMITTED").build();
        }
        LocalDate today = LocalDate.now(ZoneId.of(kycProperties.getBusinessTimezone()));
        int days = (int) ChronoUnit.DAYS.between(today, details.getPolicyExpiryDate());
        String status;
        if (days < 0) {
            status = "EXPIRED";
        } else if (days <= 30) {
            status = "EXPIRING_SOON";
        } else {
            status = "VALID";
        }
        return KycDtos.VehicleInsuranceDto.builder()
                .insuranceProvider(details.getInsuranceProvider())
                .maskedPolicyNumber(details.getMaskedPolicyNumber())
                .policyStartDate(details.getPolicyStartDate())
                .policyExpiryDate(details.getPolicyExpiryDate())
                .coverageStatus(status)
                .daysUntilExpiry(days)
                .updatedAt(details.getUpdatedAt())
                .build();
    }
}
