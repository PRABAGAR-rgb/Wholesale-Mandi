package com.freshbulk.dto.profile;

import com.freshbulk.enums.AvailabilityStatus;
import com.freshbulk.enums.BusinessType;
import com.freshbulk.enums.VerificationStatus;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class BusinessProfileDto {
    private String profileCategory; // CUSTOMER, SUPPLIER, DELIVERY_PARTNER
    private VerificationStatus verificationStatus;
    private String rejectionReason;

    // Customer fields
    private String businessName;
    private BusinessType businessType;
    private String contactPerson;
    private String businessPhone;
    private BigDecimal creditLimit;

    // Supplier fields
    private String supplierName;
    private String farmName;
    private String businessRegistrationNumber;
    private String description;
    private BigDecimal rating;

    // Shared GST
    private String gstNumber;

    // Delivery partner fields
    private String vehicleType;
    private String vehicleNumber;
    private AvailabilityStatus availabilityStatus;
}
