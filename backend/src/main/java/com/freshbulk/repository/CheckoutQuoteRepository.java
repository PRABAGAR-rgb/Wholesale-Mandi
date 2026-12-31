package com.freshbulk.repository;

import com.freshbulk.entity.CheckoutQuote;
import com.freshbulk.enums.QuoteStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CheckoutQuoteRepository extends JpaRepository<CheckoutQuote, Long> {

    Optional<CheckoutQuote> findByQuoteTokenAndUserId(String quoteToken, Long userId);

    List<CheckoutQuote> findByUserIdAndStatus(Long userId, QuoteStatus status);
}
