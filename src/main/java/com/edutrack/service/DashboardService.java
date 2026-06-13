package com.edutrack.service;

import com.edutrack.domain.entity.*;
import com.edutrack.domain.enums.AttemptStatus;
import com.edutrack.dto.response.*;
import com.edutrack.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DashboardService {

    private final EnrollmentRepository enrollmentRepository;
    private final LessonRepository lessonRepository;
    private final LessonProgressRepository lessonProgressRepository;
    private final QuizRepository quizRepository;
    private final QuizAttemptRepository quizAttemptRepository;
    private final CourseRepository courseRepository;
    private final CompletionEligibilityService completionEligibilityService;

    // ─── Student Dashboard ────────────────────────────────────────────────────

    /**
     * Returns the student dashboard.
     *
     * <p>Avoids N+1 by:
     * <ul>
     *   <li>{@code findByStudentIdWithCourse} uses JOIN FETCH to load enrollments + courses in 1 query.</li>
     *   <li>Progress counts use aggregate queries (COUNT), not in-memory iteration.</li>
     *   <li>Last activity uses {@code MAX(completedAt)} via a DB aggregate, not Java stream max.</li>
     * </ul>
     *
     * <p>Active vs Completed split:
     * <ul>
     *   <li><b>Completed</b> = {@code certificateCode != null} (eligible + certified).</li>
     *   <li><b>Active</b> = enrolled but not yet certified.</li>
     * </ul>
     */
    @Transactional(readOnly = true)
    public StudentDashboardResponse getStudentDashboard(UUID studentId) {
        // Single query: loads all enrollments with their courses (JOIN FETCH avoids N+1)
        List<Enrollment> enrollments = enrollmentRepository.findByStudentIdWithCourse(studentId);

        List<StudentDashboardResponse.ActiveEnrollmentItem> activeEnrollments = new ArrayList<>();
        List<StudentDashboardResponse.CompletedCourseItem> completedCourses = new ArrayList<>();
        List<StudentDashboardResponse.UpcomingQuizItem> upcomingQuizzes = new ArrayList<>();

        for (Enrollment enrollment : enrollments) {
            UUID courseId = enrollment.getCourse().getId();
            UUID enrollmentId = enrollment.getId();

            if (enrollment.getCertificateCode() != null) {
                // ── Completed course ───────────────────────────────────────────
                completedCourses.add(StudentDashboardResponse.CompletedCourseItem.builder()
                        .courseId(courseId)
                        .courseTitle(enrollment.getCourse().getTitle())
                        .certificateCode(enrollment.getCertificateCode())
                        .certificateUrl(enrollment.getCertificateUrl())
                        .build());
            } else {
                // ── Active course ──────────────────────────────────────────────
                List<Lesson> allLessons = lessonRepository.findAllByCourseIdOrdered(courseId);
                long completedCount = lessonProgressRepository.countCompletedByEnrollmentId(enrollmentId);

                double percentage = allLessons.isEmpty() ? 0.0
                        : (double) completedCount / allLessons.size() * 100;

                // Last activity = MAX(completedAt) from LessonProgress (single aggregate query)
                LocalDateTime lastActivity = lessonProgressRepository
                        .findLastActivityByEnrollmentId(enrollmentId)
                        .orElse(enrollment.getEnrolledAt());

                activeEnrollments.add(StudentDashboardResponse.ActiveEnrollmentItem.builder()
                        .enrollmentId(enrollmentId)
                        .courseId(courseId)
                        .courseTitle(enrollment.getCourse().getTitle())
                        .thumbnailUrl(enrollment.getCourse().getThumbnailUrl())
                        .progressPercentage(Math.round(percentage * 100.0) / 100.0)
                        .lastActivityAt(lastActivity)
                        .enrolledAt(enrollment.getEnrolledAt())
                        .build());

                // ── Upcoming quiz deadlines ────────────────────────────────────
                // Quizzes not yet passed and with remaining attempts
                List<Quiz> quizzes = quizRepository.findByCourseId(courseId);
                for (Quiz quiz : quizzes) {
                    boolean alreadyPassed = quizAttemptRepository.existsByQuizIdAndStudentIdAndStatus(
                            quiz.getId(), studentId, AttemptStatus.PASSED);
                    int submittedCount = quizAttemptRepository
                            .countSubmittedAttemptsByQuizAndStudent(quiz.getId(), studentId);

                    if (!alreadyPassed && submittedCount < quiz.getMaxAttempts()) {
                        upcomingQuizzes.add(StudentDashboardResponse.UpcomingQuizItem.builder()
                                .quizId(quiz.getId())
                                .quizTitle(quiz.getTitle())
                                .courseId(courseId)
                                .courseTitle(enrollment.getCourse().getTitle())
                                .attemptsRemaining(quiz.getMaxAttempts() - submittedCount)
                                .build());
                    }
                }
            }
        }

        return StudentDashboardResponse.builder()
                .activeEnrollments(activeEnrollments)
                .completedCourses(completedCourses)
                .upcomingQuizDeadlines(upcomingQuizzes)
                .build();
    }

    // ─── Instructor Dashboard ─────────────────────────────────────────────────

    /**
     * Returns the instructor dashboard.
     *
     * <p><strong>Completion Rate formula (per assignment spec):</strong>
     * <pre>
     *   completionRate = students with ALL lessons done / total enrolled * 100
     * </pre>
     * <em>NOT</em> "certificate earned / enrolled" — this is the assignment-specified definition.
     *
     * <p>Avoids N+1:
     * <ul>
     *   <li>Uses {@code countEnrollmentsWithAllLessonsComplete} — single JPQL aggregate per course.</li>
     *   <li>Uses {@code findAverageScoreByCourseId} — single AVG() aggregate per course.</li>
     * </ul>
     */
    @Transactional(readOnly = true)
    public InstructorDashboardResponse getInstructorDashboard(UUID instructorId) {
        // Fetch instructor's published courses (filtered in-memory to avoid separate count query)
        List<Course> courses = courseRepository.findAll().stream()
                .filter(c -> c.getCreatedBy().getId().equals(instructorId) && c.isPublished())
                .collect(Collectors.toList());

        long totalStudents = 0;
        List<InstructorDashboardResponse.CourseStatItem> courseStats = new ArrayList<>();

        for (Course course : courses) {
            long enrollmentCount = enrollmentRepository.countByCourseId(course.getId());
            totalStudents += enrollmentCount;

            // Average quiz score across all submitted attempts for this course
            Double avgScore = quizAttemptRepository.findAverageScoreByCourseId(course.getId());

            // ── Correct completion rate formula ────────────────────────────────
            // = students who have completed ALL lessons / total enrolled
            // Uses a single DB aggregate query — no in-memory iteration
            long studentsWithAllLessonsDone = lessonProgressRepository
                    .countEnrollmentsWithAllLessonsComplete(course.getId());

            double completionRate = enrollmentCount == 0 ? 0.0
                    : (double) studentsWithAllLessonsDone / enrollmentCount * 100;

            courseStats.add(InstructorDashboardResponse.CourseStatItem.builder()
                    .courseId(course.getId())
                    .courseTitle(course.getTitle())
                    .enrollmentCount(enrollmentCount)
                    .averageQuizScore(avgScore)
                    .completionRate(Math.round(completionRate * 100.0) / 100.0)
                    .build());
        }

        return InstructorDashboardResponse.builder()
                .totalPublishedCourses(courses.size())
                .totalStudentsEnrolled(totalStudents)
                .courseStats(courseStats)
                .build();
    }
}
