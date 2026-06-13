package com.edutrack.service;

import com.edutrack.domain.entity.*;
import com.edutrack.domain.enums.AttemptStatus;
import com.edutrack.dto.response.CompletionStatusResponse;
import com.edutrack.exception.ResourceNotFoundException;
import com.edutrack.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Single-responsibility service owning ALL course completion eligibility logic.
 *
 * <p>Rules for eligibility:
 * <ol>
 *   <li>ALL lessons in the course must be marked completed by the student.</li>
 *   <li>ALL quizzes belonging to the course must have at least one PASSED attempt.</li>
 * </ol>
 *
 * <p>Certificate code is generated ONCE when the student first becomes eligible.
 * Subsequent calls return the existing code without regenerating.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CompletionEligibilityService {

    private static final String CERT_PREFIX = "CERT";

    private final EnrollmentRepository enrollmentRepository;
    private final LessonRepository lessonRepository;
    private final LessonProgressRepository lessonProgressRepository;
    private final QuizRepository quizRepository;
    private final QuizAttemptRepository quizAttemptRepository;
    private final CertificateService certificateService;

    /**
     * Evaluates and returns completion status.
     * If eligible AND not yet certified, atomically generates and persists the certificate code.
     */
    @Transactional
    public CompletionStatusResponse evaluate(UUID enrollmentId, UUID studentId) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Enrollment", "id", enrollmentId));

        if (!enrollment.getStudent().getId().equals(studentId)) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "You do not have access to this enrollment.");
        }

        UUID courseId = enrollment.getCourse().getId();

        // ── 1. Check all lessons are completed ────────────────────────────────
        List<Lesson> allLessons = lessonRepository.findAllByCourseIdOrdered(courseId);
        long completedLessons = lessonProgressRepository.countCompletedByEnrollmentId(enrollmentId);
        boolean lessonsComplete = !allLessons.isEmpty() && completedLessons == allLessons.size();

        // ── 2. Check all quizzes are passed ───────────────────────────────────
        List<Quiz> quizzes = quizRepository.findByCourseId(courseId);
        boolean quizzesPassed = true;
        for (Quiz quiz : quizzes) {
            boolean passed = quizAttemptRepository.existsByQuizIdAndStudentIdAndStatus(
                    quiz.getId(), studentId, AttemptStatus.PASSED);
            if (!passed) {
                quizzesPassed = false;
                break;
            }
        }

        boolean eligible = lessonsComplete && quizzesPassed;

        // ── 3. Generate certificate exactly once ──────────────────────────────
        if (eligible && enrollment.getCertificateCode() == null) {
            String certCode = generateStableCode(enrollment);
            String certUrl  = certificateService.generateCertificatePdf(enrollment);

            enrollment.setCertificateCode(certCode);
            enrollment.setCertificateUrl(certUrl);
            enrollment.setCertificateGeneratedAt(LocalDateTime.now());
            enrollmentRepository.save(enrollment);

            log.info("Certificate generated for enrollment {} — code: {}", enrollmentId, certCode);
        }

        return CompletionStatusResponse.builder()
                .enrollmentId(enrollmentId)
                .courseId(courseId)
                .lessonsComplete(lessonsComplete)
                .quizzesPassed(quizzesPassed)
                .eligible(eligible)
                .certificateCode(enrollment.getCertificateCode())
                .build();
    }

    /**
     * Quick eligibility check (read-only) — does NOT generate a certificate.
     * Used by ReviewService to verify course is completed before allowing review.
     */
    @Transactional(readOnly = true)
    public boolean isEligible(UUID enrollmentId, UUID courseId, UUID studentId) {
        List<Lesson> allLessons = lessonRepository.findAllByCourseIdOrdered(courseId);
        long completedLessons = lessonProgressRepository.countCompletedByEnrollmentId(enrollmentId);
        boolean lessonsComplete = !allLessons.isEmpty() && completedLessons == allLessons.size();

        if (!lessonsComplete) return false;

        List<Quiz> quizzes = quizRepository.findByCourseId(courseId);
        for (Quiz quiz : quizzes) {
            boolean passed = quizAttemptRepository.existsByQuizIdAndStudentIdAndStatus(
                    quiz.getId(), studentId, AttemptStatus.PASSED);
            if (!passed) return false;
        }
        return true;
    }

    private String generateStableCode(Enrollment enrollment) {
        String courseSegment = enrollment.getCourse().getId().toString()
                .replace("-", "").substring(0, 8).toUpperCase();
        String studentSegment = enrollment.getStudent().getId().toString()
                .replace("-", "").substring(0, 8).toUpperCase();
        String enrollSegment = enrollment.getId().toString()
                .replace("-", "").substring(0, 6).toUpperCase();
        return CERT_PREFIX + "-" + courseSegment + "-" + studentSegment + "-" + enrollSegment;
    }
}
