package com.freshbulk.dto.address;

import com.freshbulk.enums.AddressType;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
public class AddressDto {
    private Long id;
    private AddressType addressType;
    private String recipientName;
    private String phoneNumber;
    private String addressLine1;
    private String addressLine2;
    private String landmark;
    private String city;
    private String district;
    private String state;
    private String postalCode;
    private String country;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private boolean isDefault;
    private Instant createdAt;
}
