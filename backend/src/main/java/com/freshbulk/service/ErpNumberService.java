package com.freshbulk.service;

import com.freshbulk.entity.ErpNumberSequence;
import com.freshbulk.entity.ErpNumberSequenceId;
import com.freshbulk.repository.ErpNumberSequenceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Concurrency-safe daily ERP document reference generator
 * (e.g. AWM-PO-20261225-000001, AWM-GRN-20261225-000001).
 */
@Service
@RequiredArgsConstructor
public class ErpNumberService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.BASIC_ISO_DATE;

    private final ErpNumberSequenceRepository sequenceRepository;
    private final PlatformTransactionManager transactionManager;

    public String nextNumber(String prefix) {
        LocalDate todayIst = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        ErpNumberSequenceId id = new ErpNumberSequenceId(prefix, todayIst);

        TransactionTemplate requiresNew = new TransactionTemplate(transactionManager);
        requiresNew.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        if (sequenceRepository.findById(id).isEmpty()) {
            try {
                requiresNew.executeWithoutResult(status ->
                        sequenceRepository.saveAndFlush(new ErpNumberSequence(id, 1L))
                );
            } catch (DataIntegrityViolationException ignored) {
                // Concurrent transaction created today's row first
            }
        }

        Long allocated = requiresNew.execute(status -> {
            ErpNumberSequence seq = sequenceRepository.findForUpdate(prefix, todayIst)
                    .orElseGet(() -> sequenceRepository.saveAndFlush(new ErpNumberSequence(id, 1L)));
            long next = seq.getNextNumber();
            seq.setNextNumber(next + 1);
            sequenceRepository.saveAndFlush(seq);
            return next;
        });

        long seqVal = allocated != null ? allocated : 1L;
        return "AWM-" + prefix + "-" + DATE_FMT.format(todayIst) + "-" + String.format("%06d", seqVal);
    }
}
