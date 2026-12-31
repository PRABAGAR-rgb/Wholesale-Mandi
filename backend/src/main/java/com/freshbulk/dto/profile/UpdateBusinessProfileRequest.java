package com.freshbulk.dto.profile;

import com.freshbulk.enums.AvailabilityStatus;
import com.freshbulk.enums.BusinessType;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Permits updating non-privileged business or delivery vehicle fields only.
 */
@Data
public class UpdateBusinessProfileRequest {

    // Customer mutable fields
    @Size(min = 2, max = 200)
    private String businessName;
    private BusinessType businessType;
    @Size(min = 2, max = 150)
    private String contactPerson;
    @Pattern(regexp = "^$|^\\+?[1-9]\\d{6,14}$")
    private String businessPhone;

    // Supplier mutable fields
    @Size(min = 2, max = 200)
    private String supplierName;
    @Size(max = 200)
    private String farmName;
    @Size(max = 2000)
    private String description;

    // Delivery partner mutable fields
    @Pattern(regexp = "^$|^(BICYCLE|TWO_WHEELER|AUTO|MINI_TRUCK|TRUCK|OTHER)$")
    private String vehicleType;
    @Size(max = 30)
    private String vehicleNumber;
    private AvailabilityStatus availabilityStatus;
}
