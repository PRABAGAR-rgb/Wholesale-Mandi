package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.phase8.TaxAndInvoiceDtos;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.TaxCalculationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Tax & GST Settings", description = "GST business configuration, HSN codes, and product tax rates")
public class TaxConfigurationController {

    private final TaxCalculationService taxCalculationService;

    @GetMapping("/admin/tax-settings")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_MANAGE_TAX_SETTINGS')")
    @Operation(summary = "View platform tax and GST registration configuration")
    public ResponseEntity<ApiResponse<TaxAndInvoiceDtos.TaxConfigurationDto>> getTaxSettings() {
        return ResponseEntity.ok(ApiResponse.ok(taxCalculationService.getConfigDto()));
    }

    @PutMapping("/super-admin/tax-settings")
    @PreAuthorize("hasRole('SUPER_ADMIN') and hasAuthority('PERM_MANAGE_TAX_SETTINGS')")
    @Operation(summary = "Update GST registration, legal name, HSN/SAC delivery settings, and financial year prefix")
    public ResponseEntity<ApiResponse<TaxAndInvoiceDtos.TaxConfigurationDto>> updateTaxSettings(
            @Valid @RequestBody TaxAndInvoiceDtos.TaxConfigurationUpdateRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Tax configuration updated successfully",
                taxCalculationService.updateTaxConfig(request, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }

    @GetMapping("/admin/tax-rates/{productId}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_MANAGE_TAX_SETTINGS')")
    @Operation(summary = "List historical and active tax rates for a product")
    public ResponseEntity<ApiResponse<List<TaxAndInvoiceDtos.ProductTaxRateDto>>> getProductTaxRates(
            @PathVariable Long productId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(taxCalculationService.listProductTaxRates(productId)));
    }

    @PostMapping("/admin/tax-rates")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and hasAuthority('PERM_MANAGE_TAX_SETTINGS')")
    @Operation(summary = "Configure GST classification, HSN code, and effective rate for a product")
    public ResponseEntity<ApiResponse<TaxAndInvoiceDtos.ProductTaxRateDto>> configureProductTaxRate(
            @Valid @RequestBody TaxAndInvoiceDtos.ProductTaxRateRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Product tax rate configured successfully",
                taxCalculationService.configureProductTaxRate(request, SecurityUtils.getCurrentUserId(), httpRequest)
        ));
    }
}
