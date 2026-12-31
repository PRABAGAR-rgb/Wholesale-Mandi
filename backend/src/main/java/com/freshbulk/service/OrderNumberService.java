package com.freshbulk.service;

import com.freshbulk.config.OrderProperties;
import com.freshbulk.entity.OrderNumberSequence;
import com.freshbulk.repository.OrderNumberSequenceRepository;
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
 * Generates concurrency-safe unique daily wholesale order numbers in the format AWM-YYYYMMDD-000001.
 */
@Service
@RequiredArgsConstructor
public class OrderNumberService {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.BASIC_ISO_DATE;

    private final OrderNumberSequenceRepository sequenceRepository;
    private final OrderProperties orderProperties;
    private final PlatformTransactionManager transactionManager;

    public String generateNextOrderNumber() {
        LocalDate todayIst = LocalDate.now(ZoneId.of(orderProperties.getBusinessTimezone()));
        TransactionTemplate requiresNew = new TransactionTemplate(transactionManager);
        requiresNew.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        // Ensure today's sequence row exists cleanly without poisoning the locking transaction
        if (sequenceRepository.findById(todayIst).isEmpty()) {
            try {
                requiresNew.executeWithoutResult(status ->
                        sequenceRepository.saveAndFlush(new OrderNumberSequence(todayIst, 1L))
                );
            } catch (DataIntegrityViolationException ignored) {
                // Another concurrent transaction initialized today's row first
            }
        }

        Long allocated = requiresNew.execute(status -> {
            OrderNumberSequence seq = sequenceRepository.findBySequenceDateForUpdate(todayIst)
                    .orElseGet(() -> sequenceRepository.saveAndFlush(new OrderNumberSequence(todayIst, 1L)));
            long next = seq.getNextNumber();
            seq.setNextNumber(next + 1);
            sequenceRepository.saveAndFlush(seq);
            return next;
        });

        long seqVal = allocated != null ? allocated : 1L;
        return "AWM-" + todayIst.format(DATE_FORMATTER) + "-" + String.format("%06d", seqVal);
    }
}
