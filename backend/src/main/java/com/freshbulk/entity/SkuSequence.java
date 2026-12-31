package com.freshbulk.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "sku_sequences")
public class SkuSequence {

    @Id
    @Column(name = "sku_prefix", nullable = false, length = 32)
    private String skuPrefix;

    @Column(name = "next_number", nullable = false)
    private Long nextNumber;
}
