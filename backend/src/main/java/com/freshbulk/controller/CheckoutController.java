package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.checkout.CheckoutQuoteDto;
import com.freshbulk.dto.checkout.CheckoutQuoteRequest;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.CheckoutService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/checkout")
@RequiredArgsConstructor
@PreAuthorize("hasRole('CUSTOMER') and hasAuthority('PERM_PLACE_ORDERS')")
@Tag(name = "Wholesale Checkout", description = "Authoritative checkout quotation generation and verification")
public class CheckoutController {

    private final CheckoutService checkoutService;

    @PostMapping("/quote")
    @Operation(summary = "Generate an authoritative checkout quotation from current cart, address, and delivery selection")
    public ResponseEntity<ApiResponse<CheckoutQuoteDto>> generateQuote(@Valid @RequestBody CheckoutQuoteRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Checkout quote generated",
                checkoutService.generateQuote(SecurityUtils.getCurrentUserId(), request)
        ));
    }

    @GetMapping("/quote/{quoteToken}")
    @Operation(summary = "Retrieve and validate an existing checkout quotation")
    public ResponseEntity<ApiResponse<CheckoutQuoteDto>> getQuote(@PathVariable String quoteToken) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Checkout quote retrieved",
                checkoutService.getQuoteByToken(SecurityUtils.getCurrentUserId(), quoteToken)
        ));
    }
}
