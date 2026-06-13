package com.edutrack.repository;

import com.edutrack.domain.entity.QuizAttempt;
import com.edutrack.domain.enums.AttemptStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface QuizAttemptRepository extends JpaRepository<QuizAttempt, UUID> {

    /**
     * Returns all submitted (non-IN_PROGRESS) attempts, newest first — for student history display.
     */
    @Query("""
        SELECT qa FROM QuizAttempt qa
        WHERE qa.quiz.id = :quizId AND qa.student.id = :studentId
        AND qa.status <> 'IN_PROGRESS'
        ORDER BY qa.submittedAt DESC
        """)
    List<QuizAttempt> findSubmittedByQuizIdAndStudentIdOrderBySubmittedAtDesc(
            @Param("quizId") UUID quizId,
            @Param("studentId") UUID studentId);

    /**
     * Returns all attempts including IN_PROGRESS, newest first.
     */
    @Query("""
        SELECT qa FROM QuizAttempt qa
        WHERE qa.quiz.id = :quizId AND qa.student.id = :studentId
        ORDER BY qa.startedAt DESC
        """)
    List<QuizAttempt> findByQuizIdAndStudentIdOrderBySubmittedAtDesc(
            @Param("quizId") UUID quizId,
            @Param("studentId") UUID studentId);

    /**
     * Find the current IN_PROGRESS attempt, if any.
     */
    @Query("""
        SELECT qa FROM QuizAttempt qa
        WHERE qa.quiz.id = :quizId AND qa.student.id = :studentId
        AND qa.status = 'IN_PROGRESS'
        """)
    Optional<QuizAttempt> findInProgressAttempt(
            @Param("quizId") UUID quizId,
            @Param("studentId") UUID studentId);

    /**
     * Count only submitted attempts (PASSED or FAILED) — used to enforce maxAttempts.
     */
    @Query("""
        SELECT COUNT(qa) FROM QuizAttempt qa
        WHERE qa.quiz.id = :quizId AND qa.student.id = :studentId
        AND qa.status <> 'IN_PROGRESS'
        """)
    int countSubmittedAttemptsByQuizAndStudent(
            @Param("quizId") UUID quizId,
            @Param("studentId") UUID studentId);

    @Query("""
        SELECT CASE WHEN COUNT(qa) > 0 THEN true ELSE false END
        FROM QuizAttempt qa
        WHERE qa.quiz.id = :quizId AND qa.student.id = :studentId AND qa.status = :status
        """)
    boolean existsByQuizIdAndStudentIdAndStatus(
            @Param("quizId") UUID quizId,
            @Param("studentId") UUID studentId,
            @Param("status") AttemptStatus status);

    @Query("""
        SELECT AVG(qa.score) FROM QuizAttempt qa
        WHERE qa.quiz.course.id = :courseId
        AND qa.status <> 'IN_PROGRESS'
        """)
    Double findAverageScoreByCourseId(@Param("courseId") UUID courseId);

    @Query("""
        SELECT qa FROM QuizAttempt qa
        WHERE qa.quiz.id IN :quizIds AND qa.student.id = :studentId
        AND qa.status <> 'IN_PROGRESS'
        """)
    List<QuizAttempt> findSubmittedByQuizIdsAndStudentId(
            @Param("quizIds") List<UUID> quizIds,
            @Param("studentId") UUID studentId);
}
