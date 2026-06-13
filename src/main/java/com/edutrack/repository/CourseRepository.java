package com.edutrack.repository;

import com.edutrack.domain.entity.Course;
import com.edutrack.domain.enums.Category;
import com.edutrack.domain.enums.Difficulty;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface CourseRepository extends JpaRepository<Course, UUID>, JpaSpecificationExecutor<Course> {

    @Query("""
        SELECT c FROM Course c
        LEFT JOIN FETCH c.createdBy u
        WHERE c.published = true
        AND (:search IS NULL OR LOWER(c.title) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(c.description) LIKE LOWER(CONCAT('%', :search, '%')))
        AND (:category IS NULL OR c.category = :category)
        AND (:difficulty IS NULL OR c.difficulty = :difficulty)
        AND (:free IS NULL OR (:free = true AND c.price = 0) OR (:free = false AND c.price > 0))
        """)
    Page<Course> searchCourses(
            @Param("search") String search,
            @Param("category") Category category,
            @Param("difficulty") Difficulty difficulty,
            @Param("free") Boolean free,
            Pageable pageable);

    @Query("""
        SELECT c FROM Course c
        LEFT JOIN c.enrollments e
        WHERE c.published = true
        GROUP BY c
        ORDER BY COUNT(e) DESC
        """)
    List<Course> findPopularCourses(Pageable pageable);

    @Query("SELECT COUNT(e) FROM Enrollment e WHERE e.course.id = :courseId")
    long countEnrollmentsByCourseId(@Param("courseId") UUID courseId);
}
