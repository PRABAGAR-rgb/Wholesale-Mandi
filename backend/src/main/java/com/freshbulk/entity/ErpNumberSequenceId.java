package com.freshbulk.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
@Embeddable
public class ErpNumberSequenceId implements Serializable {
    private static final long serialVersionUID = 1L;

    @Column(name = "seq_prefix", nullable = false, length = 20)
    private String seqPrefix;

    @Column(name = "sequence_date", nullable = false)
    private LocalDate sequenceDate;
}
