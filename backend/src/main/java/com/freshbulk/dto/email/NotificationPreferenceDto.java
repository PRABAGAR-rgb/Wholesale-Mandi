package com.freshbulk.dto.email;

import lombok.Data;

@Data
public class NotificationPreferenceDto {
    private boolean loginAlertEnabled;
    private boolean promotionalEmailEnabled;
    private boolean marketPriceAlertEnabled;
    private boolean productAvailabilityAlertEnabled;
    private boolean essentialSecurityEmailsAlwaysEnabled = true;
}
