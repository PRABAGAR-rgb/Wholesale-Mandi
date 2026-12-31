package com.freshbulk.repository;

import com.freshbulk.entity.UserProfilePhoto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserProfilePhotoRepository extends JpaRepository<UserProfilePhoto, Long> {
    Optional<UserProfilePhoto> findByUserId(Long userId);

    boolean existsByUserId(Long userId);
}
