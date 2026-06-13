package com.edutrack.repository;

import com.edutrack.domain.entity.Course;
import com.edutrack.domain.enums.Category;
import com.edutrack.domain.enums.Difficulty;
import jakarta.persistence.criteria.*;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * JPA Specification for flexible course search.
 * Supports all combinations of: search, category, difficulty, free.
 * All filters are optional — null values are ignored.
 */
public class CourseSpecification implements Specification<Course> {

    private final String search;
    private final Category category;
    private final Difficulty difficulty;
    private final Boolean free;

    public CourseSpecification(String search, Category category, Difficulty difficulty, Boolean free) {
        this.search = (search != null && search.isBlank()) ? null : search;
        this.category = category;
        this.difficulty = difficulty;
        this.free = free;
    }

    @Override
    public Predicate toPredicate(Root<Course> root, CriteriaQuery<?> query, CriteriaBuilder cb) {
        List<Predicate> predicates = new ArrayList<>();

        // Always filter to published courses only
        predicates.add(cb.isTrue(root.get("published")));

        // Full-text search on title and description
        if (search != null) {
            String pattern = "%" + search.toLowerCase() + "%";
            Predicate titleMatch = cb.like(cb.lower(root.get("title")), pattern);
            Predicate descMatch = cb.like(cb.lower(root.get("description")), pattern);
            predicates.add(cb.or(titleMatch, descMatch));
        }

        // Category filter
        if (category != null) {
            predicates.add(cb.equal(root.get("category"), category));
        }

        // Difficulty filter
        if (difficulty != null) {
            predicates.add(cb.equal(root.get("difficulty"), difficulty));
        }

        // Free filter: free=true => price == 0, free=false => price > 0
        if (free != null) {
            if (Boolean.TRUE.equals(free)) {
                predicates.add(cb.equal(root.get("price"), BigDecimal.ZERO));
            } else {
                predicates.add(cb.greaterThan(root.get("price"), BigDecimal.ZERO));
            }
        }

        return cb.and(predicates.toArray(new Predicate[0]));
    }

    /**
     * Static factory for clean usage in service layer.
     */
    public static Specification<Course> withFilters(String search, Category category,
                                                     Difficulty difficulty, Boolean free) {
        return new CourseSpecification(search, category, difficulty, free);
    }
}
