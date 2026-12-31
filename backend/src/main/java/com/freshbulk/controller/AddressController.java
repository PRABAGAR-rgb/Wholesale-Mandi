package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.address.AddressDto;
import com.freshbulk.dto.address.AddressRequest;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.AddressService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/addresses")
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
@Tag(name = "Addresses", description = "User-owned address management")
public class AddressController {

    private final AddressService addressService;

    @GetMapping
    @Operation(summary = "List addresses owned by the current user")
    public ResponseEntity<ApiResponse<List<AddressDto>>> listAddresses() {
        return ResponseEntity.ok(ApiResponse.ok(
                "Addresses retrieved",
                addressService.getUserAddresses(SecurityUtils.getCurrentUserId())
        ));
    }

    @PostMapping
    @Operation(summary = "Create a new address")
    public ResponseEntity<ApiResponse<AddressDto>> createAddress(@Valid @RequestBody AddressRequest requestDto) {
        AddressDto created = addressService.createAddress(SecurityUtils.getCurrentUserId(), requestDto);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Address saved", created));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update an address owned by the current user")
    public ResponseEntity<ApiResponse<AddressDto>> updateAddress(
            @PathVariable Long id,
            @Valid @RequestBody AddressRequest requestDto
    ) {
        AddressDto updated = addressService.updateAddress(id, SecurityUtils.getCurrentUserId(), requestDto);
        return ResponseEntity.ok(ApiResponse.ok("Address updated", updated));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete an address owned by the current user")
    public ResponseEntity<ApiResponse<Void>> deleteAddress(@PathVariable Long id) {
        addressService.deleteAddress(id, SecurityUtils.getCurrentUserId());
        return ResponseEntity.ok(ApiResponse.ok("Address deleted", null));
    }

    @PatchMapping("/{id}/default")
    @Operation(summary = "Set an address as default transactionally")
    public ResponseEntity<ApiResponse<AddressDto>> setDefaultAddress(@PathVariable Long id) {
        AddressDto updated = addressService.setDefaultAddress(id, SecurityUtils.getCurrentUserId());
        return ResponseEntity.ok(ApiResponse.ok("Default address updated", updated));
    }
}
