package com.team.project.repository;

import com.team.project.entity.TechCategory;
import com.team.project.entity.TechStack;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TechStackRepository extends JpaRepository<TechStack, Long> {

    Optional<TechStack> findByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCase(String name);

    List<TechStack> findAllByOrderByCategoryAscNameAsc();

    List<TechStack> findByCategoryOrderByNameAsc(TechCategory category);

    List<TechStack> findByNameContainingIgnoreCaseOrderByNameAsc(String keyword);

    List<TechStack> findByCategoryAndNameContainingIgnoreCaseOrderByNameAsc(TechCategory category, String keyword);
}
