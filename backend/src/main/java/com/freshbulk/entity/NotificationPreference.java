package com.freshbulk.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "notification_preferences",
        uniqueConstraints = @UniqueConstraint(name = "uk_notification_preferences_user", columnNames = "user_id")
)
public class NotificationPreference extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_notification_preferences_user"))
    private User user;

    @Column(name = "login_alert_enabled", nullable = false)
    private boolean loginAlertEnabled = true;

    @Column(name = "promotional_email_enabled", nullable = false)
    private boolean promotionalEmailEnabled = false;

    @Column(name = "market_price_alert_enabled", nullable = false)
    private boolean marketPriceAlertEnabled = false;

    @Column(name = "product_availability_alert_enabled", nullable = false)
    private boolean productAvailabilityAlertEnabled = false;
}
