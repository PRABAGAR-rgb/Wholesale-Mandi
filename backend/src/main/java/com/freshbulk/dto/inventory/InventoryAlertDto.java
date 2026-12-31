package com.freshbulk.dto.inventory;

import com.freshbulk.enums.AlertStatus;
import com.freshbulk.enums.InventoryAlertType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InventoryAlertDto {

    private Long id;
    private Long productId;
    private String productName;
    private String productSku;
    private Long batchId;
    private String batchNumber;
    private Long supplierId;
    private String supplierName;
    private InventoryAlertType alertType;
    private AlertStatus alertStatus;
    private BigDecimal thresholdQuantity;
    private BigDecimal currentQuantity;
    private String message;
    private boolean emailSent;
    private Instant lastNotifiedAt;
    private Instant resolvedAt;
    private Instant createdAt;
}
