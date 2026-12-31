package com.freshbulk.repository;

import com.freshbulk.entity.ExpenseCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ExpenseCategoryRepository extends JpaRepository<ExpenseCategory, Long> {
    List<ExpenseCategory> findByActiveTrueOrderByNameAsc();
    Optional<ExpenseCategory> findByCodeIgnoreCase(String code);
}
