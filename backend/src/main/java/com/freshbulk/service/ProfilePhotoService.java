package com.freshbulk.service;

import com.freshbulk.dto.kyc.KycDtos;
import com.freshbulk.entity.User;
import com.freshbulk.entity.UserProfilePhoto;
import com.freshbulk.exception.ForbiddenActionException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.UserProfilePhotoRepository;
import com.freshbulk.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ProfilePhotoService {

    private final UserRepository userRepository;
    private final UserProfilePhotoRepository photoRepository;
    private final DocumentStorageService documentStorageService;
    private final DocumentAccessAuditService auditService;

    @Transactional(readOnly = true)
    public KycDtos.ProfilePhotoDto getPhotoMetadata(Long userId) {
        Optional<UserProfilePhoto> existing = photoRepository.findByUserId(userId);
        if (existing.isEmpty()) {
            return KycDtos.ProfilePhotoDto.builder().hasPhoto(false).build();
        }
        UserProfilePhoto photo = existing.get();
        return KycDtos.ProfilePhotoDto.builder()
                .hasPhoto(true)
                .photoUrl(buildPhotoContentUrl(userId, photo.getUpdatedAt()))
                .contentType(photo.getContentType())
                .fileSize(photo.getFileSize())
                .widthPx(photo.getWidthPx())
                .heightPx(photo.getHeightPx())
                .updatedAt(photo.getUpdatedAt())
                .build();
    }

    @Transactional
    public KycDtos.ProfilePhotoDto uploadOrReplacePhoto(
            Long userId,
            MultipartFile file,
            String actorRole,
            HttpServletRequest request
    ) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        DocumentStorageService.StoredProfilePhoto stored = documentStorageService.storeProfilePhoto(file);
        UserProfilePhoto existing = photoRepository.findByUserId(userId).orElse(null);
        boolean replacing = existing != null;
        String oldKey = existing != null ? existing.getStorageKey() : null;

        UserProfilePhoto entity = existing != null ? existing : new UserProfilePhoto();
        entity.setUser(user);
        entity.setStorageKey(stored.storageKey());
        entity.setContentType(stored.contentType());
        entity.setFileSize(stored.fileSize());
        entity.setWidthPx(stored.widthPx());
        entity.setHeightPx(stored.heightPx());
        entity.setSha256Checksum(stored.sha256Checksum());
        entity = photoRepository.save(entity);

        String url = buildPhotoContentUrl(userId, entity.getUpdatedAt());
        user.setProfileImageUrl(url);
        userRepository.save(user);

        if (replacing && oldKey != null) {
            documentStorageService.deleteProfilePhoto(oldKey);
        }

        auditService.logAction(
                userId,
                actorRole,
                replacing ? "PROFILE_PHOTO_REPLACED" : "PROFILE_PHOTO_UPLOADED",
                "USER_PROFILE_PHOTO",
                entity.getId(),
                "SUCCESS",
                Map.of("contentType", entity.getContentType(), "fileSize", entity.getFileSize()),
                request
        );

        return KycDtos.ProfilePhotoDto.builder()
                .hasPhoto(true)
                .photoUrl(url)
                .contentType(entity.getContentType())
                .fileSize(entity.getFileSize())
                .widthPx(entity.getWidthPx())
                .heightPx(entity.getHeightPx())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    @Transactional
    public KycDtos.ProfilePhotoDto removePhoto(Long userId, String actorRole, HttpServletRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        Optional<UserProfilePhoto> existing = photoRepository.findByUserId(userId);
        if (existing.isPresent()) {
            UserProfilePhoto photo = existing.get();
            String oldKey = photo.getStorageKey();
            Long photoId = photo.getId();
            photoRepository.delete(photo);
            documentStorageService.deleteProfilePhoto(oldKey);
            auditService.logAction(
                    userId,
                    actorRole,
                    "PROFILE_PHOTO_REMOVED",
                    "USER_PROFILE_PHOTO",
                    photoId,
                    "SUCCESS",
                    Map.of("userId", userId),
                    request
            );
        }

        user.setProfileImageUrl(null);
        userRepository.save(user);

        return KycDtos.ProfilePhotoDto.builder().hasPhoto(false).build();
    }

    @Transactional(readOnly = true)
    public LoadedPhoto loadPhotoResource(Long targetUserId, Long requesterId, boolean privilegedViewer) {
        if (!targetUserId.equals(requesterId) && !privilegedViewer) {
            throw new ForbiddenActionException("You are not authorized to view this user's profile photo.");
        }
        UserProfilePhoto photo = photoRepository.findByUserId(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Profile photo not found."));
        Resource resource = documentStorageService.loadProfilePhoto(photo.getStorageKey());
        return new LoadedPhoto(resource, photo.getContentType());
    }

    private String buildPhotoContentUrl(Long userId, Instant updatedAt) {
        long version = updatedAt != null ? updatedAt.toEpochMilli() : Instant.now().toEpochMilli();
        return "/api/v1/profile/photo/users/" + userId + "/content?v=" + version;
    }

    public record LoadedPhoto(Resource resource, String contentType) {
    }
}
