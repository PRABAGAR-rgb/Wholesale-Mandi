package com.freshbulk.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "tax_configurations")
public class TaxConfiguration extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "gst_registered", nullable = false)
    private boolean gstRegistered = false;

    @Column(name = "legal_business_name", nullable = false, length = 200)
    private String legalBusinessName = "Arun Wholesale Mandi";

    @Column(name = "trade_name", nullable = false, length = 200)
    private String tradeName = "FreshBulk - Arun Wholesale Mandi";

    @Column(name = "gstin", length = 20)
    private String gstin;

    @Column(name = "registered_address", nullable = false, length = 500)
    private String registeredAddress = "Koyambedu Wholesale Market Complex, Chennai, Tamil Nadu - 600092";

    @Column(name = "state_name", nullable = false, length = 100)
    private String stateName = "Tamil Nadu";

    @Column(name = "state_code", nullable = false, length = 10)
    private String stateCode = "33";

    @Column(name = "default_place_of_supply", nullable = false, length = 100)
    private String defaultPlaceOfSupply = "Tamil Nadu";

    @Column(name = "prices_tax_inclusive", nullable = false)
    private boolean pricesTaxInclusive = false;

    @Column(name = "delivery_charge_tax_rate", nullable = false, precision = 5, scale = 2)
    private BigDecimal deliveryChargeTaxRate = BigDecimal.ZERO;

    @Column(name = "delivery_charge_sac_code", length = 20)
    private String deliveryChargeSacCode = "996511";

    @Column(name = "invoice_prefix", nullable = false, length = 16)
    private String invoicePrefix = "AWM";

    @Column(name = "financial_year_code", nullable = false, length = 16)
    private String financialYearCode = "26-27";

    @Column(name = "default_document_terms", length = 1000)
    private String defaultDocumentTerms = "Goods once verified and accepted at delivery are subject to FreshBulk wholesale return window policy.";

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by", foreignKey = @ForeignKey(name = "fk_tc_updated_by"))
    private User updatedBy;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;
}
