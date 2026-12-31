package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.common.PagedResponse;
import com.freshbulk.dto.phase8.DeliveryPhase8Dtos;
import com.freshbulk.enums.CodSettlementStatus;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.CodSettlementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
@Tag(name = "COD Settlements", description = "Admin review and batch settlement of Cash-on-Delivery partner collections")
public class CodSettlementController {

    private final CodSettlementService codSettlementService;

    @GetMapping("/cod-collections/unsettled")
    @PreAuthorize("hasAuthority('PERM_APPROVE_COD_SETTLEMENT')")
    @Operation(summary = "List unsettled COD collections awaiting delivery partner handover")
    public ResponseEntity<ApiResponse<List<DeliveryPhase8Dtos.CodCollectionDto>>> unsettledCollections(
            @RequestParam(required = false) Long partnerId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(codSettlementService.listUnsettledCollections(partnerId)));
    }

    @GetMapping("/cod-settlements")
    @PreAuthorize("hasAuthority('PERM_APPROVE_COD_SETTLEMENT')")
    @Operation(summary = "Search verified COD settlement batches")
    public ResponseEntity<ApiResponse<PagedResponse<DeliveryPhase8Dtos.CodSettlementDto>>> searchSettlements(
            @RequestParam(required = false) Long partnerId,
            @RequestParam(required = false) CodSettlementStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(codSettlementService.searchSettlements(partnerId, status, page, size)));
    }

    @PostMapping("/cod-settlements")
    @PreAuthorize("hasAuthority('PERM_APPROVE_COD_SETTLEMENT')")
    @Operation(summary = "Verify and record a COD batch settlement against unsettled partner collections")
    public ResponseEntity<ApiResponse<DeliveryPhase8Dtos.CodSettlementDto>> createSettlement(
            @Valid @RequestBody DeliveryPhase8Dtos.CreateCodSettlementRequest req,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(
                        "COD settlement recorded and verified",
                        codSettlementService.createSettlement(req, SecurityUtils.getCurrentUserId(), httpRequest)
                ));
    }
}
