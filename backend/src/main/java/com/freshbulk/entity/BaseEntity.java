package com.freshbulk.entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/**
 * Base mapped superclass providing UTC created_at and updated_at audit timestamps.
 */
@Getter
@Setter
@MappedSuperclass
public abstract class BaseEntity extends CreatedAtEntity {

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreateTimestamps() {
        Instant now = Instant.now();
        if (getCreatedAt() == null) {
            setCreatedAt(now);
        }
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdateTimestamp() {
        this.updatedAt = Instant.now();
    }
}
