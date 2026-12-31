package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.kyc.KycDtos;
import com.freshbulk.security.CustomUserDetails;
import com.freshbulk.security.SecurityUtils;
import com.freshbulk.service.ProfilePhotoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/v1/profile/photo")
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
@Tag(name = "Profile Photo", description = "Authenticated circular profile photo upload, view, replace, and removal")
public class ProfilePhotoController {

    private final ProfilePhotoService profilePhotoService;

    @GetMapping
    @Operation(summary = "Get current authenticated user's profile photo metadata")
    public ResponseEntity<ApiResponse<KycDtos.ProfilePhotoDto>> getMyPhotoMetadata() {
        return ResponseEntity.ok(ApiResponse.ok(
                "Profile photo status retrieved",
                profilePhotoService.getPhotoMetadata(SecurityUtils.getCurrentUserId())
        ));
    }

    @GetMapping("/content")
    @Operation(summary = "Download authenticated user's own profile photo image bytes")
    public ResponseEntity<Resource> downloadOwnPhoto(
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        ProfilePhotoService.LoadedPhoto loaded = profilePhotoService.loadPhotoResource(
                principal.getId(), principal.getId(), false
        );
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(loaded.contentType()))
                .cacheControl(CacheControl.maxAge(5, TimeUnit.MINUTES).cachePrivate())
                .header("X-Content-Type-Options", "nosniff")
                .body(loaded.resource());
    }

    @GetMapping("/users/{userId}/content")
    @Operation(summary = "Download profile photo bytes (owner or authorized Admin/Super Admin)")
    public ResponseEntity<Resource> downloadUserPhoto(
            @PathVariable Long userId,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        boolean isPrivileged = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN")
                        || a.getAuthority().equals("ROLE_SUPER_ADMIN")
                        || a.getAuthority().equals("PERM_MANAGE_USERS")
                        || a.getAuthority().equals("PERM_VIEW_KYC_DOCUMENTS")
                        || a.getAuthority().equals("PERM_MANAGE_DELIVERY_PARTNERS")
                        || a.getAuthority().equals("PERM_MANAGE_CUSTOMERS"));
        ProfilePhotoService.LoadedPhoto loaded = profilePhotoService.loadPhotoResource(
                userId, principal.getId(), isPrivileged
        );
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(loaded.contentType()))
                .cacheControl(CacheControl.maxAge(5, TimeUnit.MINUTES).cachePrivate())
                .header("X-Content-Type-Options", "nosniff")
                .body(loaded.resource());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload or replace own profile photo (JPG, JPEG, PNG, WEBP <= 5 MB)")
    public ResponseEntity<ApiResponse<KycDtos.ProfilePhotoDto>> uploadPhoto(
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal CustomUserDetails principal,
            HttpServletRequest request
    ) {
        String role = principal.getRoles().stream().findFirst().map(Enum::name).orElse("USER");
        return ResponseEntity.ok(ApiResponse.ok(
                "Profile photo saved",
                profilePhotoService.uploadOrReplacePhoto(principal.getId(), file, role, request)
        ));
    }

    @DeleteMapping
    @Operation(summary = "Remove own profile photo and revert to initials avatar")
    public ResponseEntity<ApiResponse<KycDtos.ProfilePhotoDto>> removePhoto(
            @AuthenticationPrincipal CustomUserDetails principal,
            HttpServletRequest request
    ) {
        String role = principal.getRoles().stream().findFirst().map(Enum::name).orElse("USER");
        return ResponseEntity.ok(ApiResponse.ok(
                "Profile photo removed",
                profilePhotoService.removePhoto(principal.getId(), role, request)
        ));
    }
}
