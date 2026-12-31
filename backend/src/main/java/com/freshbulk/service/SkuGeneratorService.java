package com.freshbulk.service;

import com.freshbulk.entity.SkuSequence;
import com.freshbulk.repository.ProductRepository;
import com.freshbulk.repository.SkuSequenceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Concurrency-safe wholesale vegetable SKU generator (e.g. AWM-TOM-0001).
 */
@Service
@RequiredArgsConstructor
public class SkuGeneratorService {

    private final SkuSequenceRepository skuSequenceRepository;
    private final ProductRepository productRepository;

    @Transactional(propagation = Propagation.MANDATORY)
    public String generateUniqueSku(String productName) {
        String code = extractThreeLetterCode(productName);
        String prefix = "AWM-" + code;

        SkuSequence sequence = skuSequenceRepository.findByPrefixForUpdate(prefix)
                .orElseGet(() -> skuSequenceRepository.saveAndFlush(new SkuSequence(prefix, 1L)));

        long current = sequence.getNextNumber();
        String candidate;
        do {
            candidate = String.format("%s-%04d", prefix, current);
            current++;
        } while (productRepository.existsBySku(candidate));

        sequence.setNextNumber(current);
        skuSequenceRepository.save(sequence);
        return candidate;
    }

    private String extractThreeLetterCode(String productName) {
        String letters = productName == null
                ? ""
                : productName.toUpperCase(Locale.ROOT).replaceAll("[^A-Z]", "");
        if (letters.length() >= 3) {
            return letters.substring(0, 3);
        }
        return (letters + "VEG").substring(0, 3);
    }
}
