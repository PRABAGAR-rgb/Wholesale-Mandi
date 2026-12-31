package com.freshbulk.repository;

import com.freshbulk.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    Optional<Category> findBySlug(String slug);

    Optional<Category> findBySlugAndIsActiveTrue(String slug);

    boolean existsBySlug(String slug);

    boolean existsByParentId(Long parentId);

    List<Category> findAllByOrderByDisplayOrderAscNameAsc();

    List<Category> findByIsActiveTrueOrderByDisplayOrderAsc();

    List<Category> findByParentIsNullAndIsActiveTrueOrderByDisplayOrderAsc();

    List<Category> findByParentIdAndIsActiveTrueOrderByDisplayOrderAsc(Long parentId);
}
