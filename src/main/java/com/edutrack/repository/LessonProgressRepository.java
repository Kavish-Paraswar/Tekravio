package com.edutrack.repository;

import com.edutrack.domain.entity.LessonProgress;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface LessonProgressRepository extends JpaRepository<LessonProgress, UUID> {

    Optional<LessonProgress> findByEnrollmentIdAndLessonId(UUID enrollmentId, UUID lessonId);

    @Query("SELECT lp FROM LessonProgress lp WHERE lp.enrollment.id = :enrollmentId")
    List<LessonProgress> findByEnrollmentId(@Param("enrollmentId") UUID enrollmentId);

    @Query("""
        SELECT COUNT(lp) FROM LessonProgress lp
        WHERE lp.enrollment.id = :enrollmentId AND lp.completed = true
        """)
    long countCompletedByEnrollmentId(@Param("enrollmentId") UUID enrollmentId);

    @Query("""
        SELECT lp.lesson.id FROM LessonProgress lp
        WHERE lp.enrollment.id = :enrollmentId AND lp.completed = false
        """)
    List<UUID> findIncompleteLessonIdsByEnrollmentId(@Param("enrollmentId") UUID enrollmentId);

    /**
     * Returns the MAX completedAt across all completed lessons for this enrollment.
     * Used for "last activity" in the student dashboard.
     */
    @Query("""
        SELECT MAX(lp.completedAt) FROM LessonProgress lp
        WHERE lp.enrollment.id = :enrollmentId AND lp.completed = true
        """)
    Optional<LocalDateTime> findLastActivityByEnrollmentId(@Param("enrollmentId") UUID enrollmentId);

    /**
     * Counts enrollments in a course where ALL lessons are completed.
     * Used for the instructor dashboard's accurate completion rate formula.
     * completion rate = students with all lessons done / total enrolled
     */
    @Query("""
        SELECT COUNT(DISTINCT e.id) FROM Enrollment e
        WHERE e.course.id = :courseId
        AND (
            SELECT COUNT(l.id) FROM Lesson l
            WHERE l.module.course.id = :courseId
        ) > 0
        AND (
            SELECT COUNT(l.id) FROM Lesson l
            WHERE l.module.course.id = :courseId
        ) = (
            SELECT COUNT(lp.id) FROM LessonProgress lp
            WHERE lp.enrollment.id = e.id AND lp.completed = true
        )
        """)
    long countEnrollmentsWithAllLessonsComplete(@Param("courseId") UUID courseId);
}
