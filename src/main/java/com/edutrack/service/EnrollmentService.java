package com.edutrack.service;

import com.edutrack.domain.entity.*;
import com.edutrack.domain.enums.LessonType;
import com.edutrack.dto.request.WatchProgressRequest;
import com.edutrack.dto.response.*;
import com.edutrack.exception.*;
import com.edutrack.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class EnrollmentService {

    /** VIDEO lessons must be >= 80% watched before marking complete. */
    public static final double VIDEO_COMPLETION_THRESHOLD = 80.0;

    /** ARTICLE lessons must be open for >= 2 minutes before marking complete. */
    public static final long ARTICLE_MIN_READ_MINUTES = 2;

    private final EnrollmentRepository enrollmentRepository;
    private final CourseRepository courseRepository;
    private final UserRepository userRepository;
    private final LessonRepository lessonRepository;
    private final LessonProgressRepository lessonProgressRepository;
    private final CompletionEligibilityService completionEligibilityService;

    // ─── Enrollment ──────────────────────────────────────────────────────────

    @Transactional
    public EnrollmentResponse enrollStudent(UUID studentId, UUID courseId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course", "id", courseId));

        if (!course.isPublished()) {
            throw new CourseNotPublishedException(
                    "Cannot enroll in course '" + course.getTitle() + "': course is not published.");
        }

        if (enrollmentRepository.existsByStudentIdAndCourseId(studentId, courseId)) {
            throw new AlreadyEnrolledException(
                    "You are already enrolled in course '" + course.getTitle() + "'.");
        }

        User student = userRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", studentId));

        Enrollment enrollment = Enrollment.builder()
                .student(student)
                .course(course)
                .lastActivityAt(LocalDateTime.now())
                .build();

        return mapToEnrollmentResponse(enrollmentRepository.save(enrollment));
    }

    // ─── Progress ────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public ProgressResponse getProgress(UUID enrollmentId, UUID requestingStudentId) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Enrollment", "id", enrollmentId));

        if (!enrollment.getStudent().getId().equals(requestingStudentId)) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "You do not have access to this enrollment.");
        }

        List<Lesson> allLessons = lessonRepository.findAllByCourseIdOrdered(enrollment.getCourse().getId());
        int totalLessons = allLessons.size();
        long completedLessons = lessonProgressRepository.countCompletedByEnrollmentId(enrollmentId);

        List<UUID> completedIds = lessonProgressRepository.findByEnrollmentId(enrollmentId).stream()
                .filter(LessonProgress::isCompleted)
                .map(lp -> lp.getLesson().getId())
                .collect(Collectors.toList());

        List<UUID> allIncomplete = allLessons.stream()
                .map(Lesson::getId)
                .filter(id -> !completedIds.contains(id))
                .collect(Collectors.toList());

        double percentage = totalLessons == 0 ? 0 : (double) completedLessons / totalLessons * 100;

        return ProgressResponse.builder()
                .enrollmentId(enrollmentId)
                .courseId(enrollment.getCourse().getId())
                .courseTitle(enrollment.getCourse().getTitle())
                .totalLessons(totalLessons)
                .completedLessons(completedLessons)
                .percentage(Math.round(percentage * 100.0) / 100.0)
                .incompleteLessonIds(allIncomplete)
                .build();
    }

    // ─── Completion Status ────────────────────────────────────────────────────

    @Transactional
    public CompletionStatusResponse getCompletionStatus(UUID enrollmentId, UUID studentId) {
        return completionEligibilityService.evaluate(enrollmentId, studentId);
    }

    // ─── VIDEO watch progress ─────────────────────────────────────────────────

    /**
     * Records video watch progress for a VIDEO lesson.
     * This is the prerequisite for calling markLessonComplete on a VIDEO lesson.
     *
     * @return current watch state, including whether the lesson is now unlocked for completion
     */
    @Transactional
    public WatchProgressResponse reportWatchProgress(UUID lessonId, UUID studentId,
                                                      WatchProgressRequest request) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new ResourceNotFoundException("Lesson", "id", lessonId));

        UUID courseId = lesson.getModule().getCourse().getId();
        Enrollment enrollment = enrollmentRepository.findByStudentIdAndCourseId(studentId, courseId)
                .orElseThrow(() -> new NotEnrolledException(
                        "You must be enrolled in this course to track lesson progress."));

        LessonProgress progress = lessonProgressRepository
                .findByEnrollmentIdAndLessonId(enrollment.getId(), lessonId)
                .orElse(null);

        if (progress == null) {
            progress = LessonProgress.builder()
                    .enrollment(enrollment)
                    .lesson(lesson)
                    .build();
        }

        // Update watch metrics (only ever advance forward — never allow regression)
        if (request.getWatchPercentage() > progress.getWatchPercentage()) {
            progress.setWatchPercentage(request.getWatchPercentage());
        }
        if (request.getWatchedMinutes() > progress.getWatchedMinutes()) {
            progress.setWatchedMinutes(request.getWatchedMinutes());
        }

        lessonProgressRepository.save(progress);

        // Update enrollment last activity
        enrollment.setLastActivityAt(LocalDateTime.now());
        enrollmentRepository.save(enrollment);

        boolean unlocked = progress.getWatchPercentage() >= VIDEO_COMPLETION_THRESHOLD;

        return WatchProgressResponse.builder()
                .lessonId(lessonId)
                .lessonTitle(lesson.getTitle())
                .lessonType(lesson.getType())
                .watchPercentage(progress.getWatchPercentage())
                .watchedMinutes(progress.getWatchedMinutes())
                .unlockedForCompletion(unlocked)
                .completed(progress.isCompleted())
                .completedAt(progress.getCompletedAt())
                .message(unlocked
                        ? "Video watched sufficiently. You may now mark this lesson complete."
                        : String.format("Watch %.0f%% more to unlock completion (%.1f%% / 80%% required).",
                                VIDEO_COMPLETION_THRESHOLD - progress.getWatchPercentage(),
                                progress.getWatchPercentage()))
                .build();
    }

    // ─── ARTICLE open tracking ────────────────────────────────────────────────

    /**
     * Records when a student opens an article lesson.
     * After ARTICLE_MIN_READ_MINUTES have elapsed, the lesson becomes eligible for completion.
     */
    @Transactional
    public WatchProgressResponse openArticle(UUID lessonId, UUID studentId) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new ResourceNotFoundException("Lesson", "id", lessonId));

        UUID courseId = lesson.getModule().getCourse().getId();
        Enrollment enrollment = enrollmentRepository.findByStudentIdAndCourseId(studentId, courseId)
                .orElseThrow(() -> new NotEnrolledException(
                        "You must be enrolled to read this article."));

        LessonProgress progress = lessonProgressRepository
                .findByEnrollmentIdAndLessonId(enrollment.getId(), lessonId)
                .orElse(null);

        if (progress == null) {
            progress = LessonProgress.builder()
                    .enrollment(enrollment)
                    .lesson(lesson)
                    .articleOpenedAt(LocalDateTime.now())
                    .build();
        } else if (progress.getArticleOpenedAt() == null) {
            progress.setArticleOpenedAt(LocalDateTime.now());
        }
        // If already opened, don't reset the timestamp

        lessonProgressRepository.save(progress);
        enrollment.setLastActivityAt(LocalDateTime.now());
        enrollmentRepository.save(enrollment);

        long minutesSinceOpened = progress.getArticleOpenedAt() != null
                ? ChronoUnit.MINUTES.between(progress.getArticleOpenedAt(), LocalDateTime.now())
                : 0;

        boolean readTimeElapsed = minutesSinceOpened >= ARTICLE_MIN_READ_MINUTES;

        return WatchProgressResponse.builder()
                .lessonId(lessonId)
                .lessonTitle(lesson.getTitle())
                .lessonType(lesson.getType())
                .articleOpenedAt(progress.getArticleOpenedAt())
                .minutesSinceOpened(minutesSinceOpened)
                .readTimeElapsed(readTimeElapsed)
                .completed(progress.isCompleted())
                .completedAt(progress.getCompletedAt())
                .message(readTimeElapsed
                        ? "Minimum read time reached. You may now mark this lesson complete."
                        : String.format("Please read for %d more minute(s) before marking complete.",
                                ARTICLE_MIN_READ_MINUTES - minutesSinceOpened))
                .build();
    }

    // ─── Lesson Completion ───────────────────────────────────────────────────

    /**
     * Marks a lesson as complete.
     *
     * <strong>Business rules enforced here:</strong>
     * <ul>
     *   <li>Student must be enrolled in the course.</li>
     *   <li>VIDEO lesson: watchPercentage must be >= {@value #VIDEO_COMPLETION_THRESHOLD}%.</li>
     *   <li>ARTICLE lesson: must have been opened >= {@value #ARTICLE_MIN_READ_MINUTES} minutes ago.</li>
     *   <li>QUIZ lessons: no additional watch gate (quiz itself is the gate).</li>
     *   <li>Calling this a second time is <em>idempotent</em> — returns 200 OK with existing state.</li>
     * </ul>
     */
    @Transactional
    public LessonProgressResponse markLessonComplete(UUID lessonId, UUID studentId) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new ResourceNotFoundException("Lesson", "id", lessonId));

        UUID courseId = lesson.getModule().getCourse().getId();
        Enrollment enrollment = enrollmentRepository.findByStudentIdAndCourseId(studentId, courseId)
                .orElseThrow(() -> new NotEnrolledException(
                        "You must be enrolled in this course to mark lessons complete."));

        LessonProgress progress = lessonProgressRepository
                .findByEnrollmentIdAndLessonId(enrollment.getId(), lessonId)
                .orElse(null);

        // ── Idempotency check ─────────────────────────────────────────────────
        // If already complete, return the existing state with 200 OK — no duplicate save.
        if (progress != null && progress.isCompleted()) {
            return LessonProgressResponse.builder()
                    .lessonId(lessonId)
                    .lessonTitle(lesson.getTitle())
                    .completed(true)
                    .completedAt(progress.getCompletedAt())
                    .build();
        }

        // ── Lesson consumption validation ─────────────────────────────────────
        switch (lesson.getType()) {
            case VIDEO -> {
                double watched = progress != null ? progress.getWatchPercentage() : 0.0;
                if (watched < VIDEO_COMPLETION_THRESHOLD) {
                    throw new UnauthorizedLessonCompletionException(
                            String.format(
                                "Cannot mark VIDEO lesson '%s' complete: you have watched %.1f%% " +
                                "(minimum %.0f%% required). Use POST /api/progress/lessons/{id}/watch to update progress.",
                                lesson.getTitle(), watched, VIDEO_COMPLETION_THRESHOLD));
                }
            }
            case ARTICLE -> {
                LocalDateTime openedAt = progress != null ? progress.getArticleOpenedAt() : null;
                if (openedAt == null) {
                    throw new UnauthorizedLessonCompletionException(
                            "Cannot mark ARTICLE lesson '" + lesson.getTitle() + "' complete: " +
                            "you must open it first. Use POST /api/progress/lessons/{id}/open.");
                }
                long minutesRead = ChronoUnit.MINUTES.between(openedAt, LocalDateTime.now());
                if (minutesRead < ARTICLE_MIN_READ_MINUTES) {
                    throw new UnauthorizedLessonCompletionException(
                            String.format(
                                "Cannot mark ARTICLE lesson '%s' complete: minimum read time is %d minute(s) " +
                                "(opened %d minute(s) ago).",
                                lesson.getTitle(), ARTICLE_MIN_READ_MINUTES, minutesRead));
                }
            }
            case QUIZ -> {
                // No extra gate for QUIZ-type lessons — the quiz attempt itself is the gate.
            }
        }

        // ── Create or update progress record ──────────────────────────────────
        if (progress == null) {
            progress = LessonProgress.builder()
                    .enrollment(enrollment)
                    .lesson(lesson)
                    .build();
        }

        progress.setCompleted(true);
        progress.setCompletedAt(LocalDateTime.now());
        lessonProgressRepository.save(progress);

        enrollment.setLastActivityAt(LocalDateTime.now());
        enrollmentRepository.save(enrollment);

        return LessonProgressResponse.builder()
                .lessonId(lessonId)
                .lessonTitle(lesson.getTitle())
                .completed(true)
                .completedAt(progress.getCompletedAt())
                .build();
    }

    // ─── Mapping ─────────────────────────────────────────────────────────────

    private EnrollmentResponse mapToEnrollmentResponse(Enrollment enrollment) {
        return EnrollmentResponse.builder()
                .id(enrollment.getId())
                .courseId(enrollment.getCourse().getId())
                .courseTitle(enrollment.getCourse().getTitle())
                .studentId(enrollment.getStudent().getId())
                .studentName(enrollment.getStudent().getFullName())
                .enrolledAt(enrollment.getEnrolledAt())
                .certificateCode(enrollment.getCertificateCode())
                .certificateUrl(enrollment.getCertificateUrl())
                .build();
    }
}
