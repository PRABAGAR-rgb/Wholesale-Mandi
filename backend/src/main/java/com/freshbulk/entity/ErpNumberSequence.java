package com.freshbulk.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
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
@Table(name = "erp_number_sequences")
public class ErpNumberSequence {

    @EmbeddedId
    private ErpNumberSequenceId id;

    @Column(name = "next_number", nullable = false)
    private long nextNumber = 1L;
}
