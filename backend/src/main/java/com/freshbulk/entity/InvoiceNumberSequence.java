package com.freshbulk.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@IdClass(InvoiceNumberSequenceId.class)
@Table(name = "invoice_number_sequences")
public class InvoiceNumberSequence {

    @Id
    @Column(name = "document_type", nullable = false, length = 30)
    private String documentType;

    @Id
    @Column(name = "financial_year", nullable = false, length = 16)
    private String financialYear;

    @Column(name = "next_number", nullable = false)
    private Long nextNumber = 1L;
}
