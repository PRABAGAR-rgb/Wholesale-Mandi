package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.profile.BusinessProfileDto;
import com.freshbulk.dto.profile.UpdateBusinessProfileRequest;
import com.freshbulk.dto.user.UpdateProfileRequest;
import com.freshbulk.dto.user.UserProfileDto;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.ProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/profile")
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
@Tag(name = "Profile", description = "Personal and business profile management")
public class ProfileController {

    private final ProfileService profileService;

    @GetMapping
    @Operation(summary = "Get personal profile")
    public ResponseEntity<ApiResponse<UserProfileDto>> getPersonalProfile() {
        return ResponseEntity.ok(ApiResponse.ok(
                "Personal profile retrieved",
                profileService.getPersonalProfile(SecurityUtils.getCurrentUserId())
        ));
    }

    @PatchMapping
    @Operation(summary = "Update allowed personal profile fields")
    public ResponseEntity<ApiResponse<UserProfileDto>> updatePersonalProfile(
            @Valid @RequestBody UpdateProfileRequest requestDto
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Personal profile updated",
                profileService.updatePersonalProfile(SecurityUtils.getCurrentUserId(), requestDto)
        ));
    }

    @GetMapping("/business")
    @Operation(summary = "Get business, supplier, or delivery profile")
    public ResponseEntity<ApiResponse<BusinessProfileDto>> getBusinessProfile() {
        return ResponseEntity.ok(ApiResponse.ok(
                "Business profile retrieved",
                profileService.getBusinessProfile(SecurityUtils.getCurrentUserId())
        ));
    }

    @PatchMapping("/business")
    @Operation(summary = "Update permitted business or delivery vehicle fields")
    public ResponseEntity<ApiResponse<BusinessProfileDto>> updateBusinessProfile(
            @Valid @RequestBody UpdateBusinessProfileRequest requestDto
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Business profile updated",
                profileService.updateBusinessProfile(SecurityUtils.getCurrentUserId(), requestDto)
        ));
    }
}
