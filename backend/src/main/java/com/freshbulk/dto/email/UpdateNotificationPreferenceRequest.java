package com.freshbulk.dto.email;

import lombok.Data;

@Data
public class UpdateNotificationPreferenceRequest {
    private Boolean loginAlertEnabled;
    private Boolean promotionalEmailEnabled;
    private Boolean marketPriceAlertEnabled;
    private Boolean productAvailabilityAlertEnabled;
}
