package com.edutrack.repository;

import com.edutrack.domain.entity.Lesson;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface LessonRepository extends JpaRepository<Lesson, UUID> {

    @Query("""
        SELECT l FROM Lesson l
        JOIN l.module m
        WHERE m.course.id = :courseId
        ORDER BY m.moduleOrder ASC, l.lessonOrder ASC
        """)
    List<Lesson> findAllByCourseIdOrdered(@Param("courseId") UUID courseId);

    @Query("SELECT COUNT(lp) FROM LessonProgress lp WHERE lp.lesson.id = :lessonId AND lp.completed = true")
    long countCompletedProgressByLessonId(@Param("lessonId") UUID lessonId);
}
