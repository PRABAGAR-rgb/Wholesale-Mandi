package com.freshbulk.entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/**
 * Base mapped superclass providing UTC creation timestamps for immutable/append-only entities.
 */
@Getter
@Setter
@MappedSuperclass
public abstract class CreatedAtEntity {

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreateTimestamp() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }
}
