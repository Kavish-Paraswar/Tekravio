package com.edutrack.repository;

import com.edutrack.domain.entity.Quiz;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface QuizRepository extends JpaRepository<Quiz, UUID> {

    @Query("SELECT q FROM Quiz q WHERE q.course.id = :courseId")
    List<Quiz> findByCourseId(@Param("courseId") UUID courseId);

    @Query("SELECT q FROM Quiz q JOIN FETCH q.questions WHERE q.id = :quizId")
    java.util.Optional<Quiz> findByIdWithQuestions(@Param("quizId") UUID quizId);
}
