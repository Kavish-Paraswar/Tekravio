package com.edutrack.repository;

import com.edutrack.domain.entity.Enrollment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EnrollmentRepository extends JpaRepository<Enrollment, UUID> {

    Optional<Enrollment> findByStudentIdAndCourseId(UUID studentId, UUID courseId);

    boolean existsByStudentIdAndCourseId(UUID studentId, UUID courseId);

    @Query("""
        SELECT e FROM Enrollment e
        JOIN FETCH e.course c
        JOIN FETCH c.createdBy
        WHERE e.student.id = :studentId
        """)
    List<Enrollment> findByStudentIdWithCourse(@Param("studentId") UUID studentId);

    @Query("""
        SELECT e FROM Enrollment e
        JOIN FETCH e.student
        JOIN FETCH e.course
        WHERE e.enrolledAt < :cutoff
        """)
    List<Enrollment> findEnrollmentsOlderThan(@Param("cutoff") LocalDateTime cutoff);

    @Query("SELECT COUNT(e) FROM Enrollment e WHERE e.course.id = :courseId")
    long countByCourseId(@Param("courseId") UUID courseId);

    @Query("""
        SELECT e FROM Enrollment e
        JOIN FETCH e.course c
        WHERE e.course.id = :courseId
        """)
    List<Enrollment> findByCourseId(@Param("courseId") UUID courseId);
}
