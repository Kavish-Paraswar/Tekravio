package com.edutrack.scheduler;

import com.edutrack.domain.entity.Enrollment;
import com.edutrack.repository.EnrollmentRepository;
import com.edutrack.repository.LessonProgressRepository;
import com.edutrack.repository.LessonRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class ReminderScheduler {

    private final EnrollmentRepository enrollmentRepository;
    private final LessonRepository lessonRepository;
    private final LessonProgressRepository lessonProgressRepository;

    /**
     * Daily job: logs students enrolled more than 7 days ago with less than 10% progress.
     * Runs every day at 8:00 AM.
     */
    @Scheduled(cron = "0 0 8 * * *")
    @Transactional(readOnly = true)
    public void sendProgressReminders() {
        log.info("=== Running daily progress reminder scheduler ===");

        LocalDateTime cutoff = LocalDateTime.now().minusDays(7);
        List<Enrollment> staleEnrollments = enrollmentRepository.findEnrollmentsOlderThan(cutoff);

        int reminderCount = 0;
        for (Enrollment enrollment : staleEnrollments) {
            // Skip already completed courses
            if (enrollment.getCertificateCode() != null) {
                continue;
            }

            List<?> allLessons = lessonRepository.findAllByCourseIdOrdered(enrollment.getCourse().getId());
            int totalLessons = allLessons.size();

            if (totalLessons == 0) continue;

            long completedLessons = lessonProgressRepository.countCompletedByEnrollmentId(enrollment.getId());
            double progressPct = (double) completedLessons / totalLessons * 100;

            if (progressPct < 10.0) {
                log.warn("[REMINDER] Student '{}' (id={}) enrolled in course '{}' {} days ago with only {}% progress. Consider sending a reminder.",
                        enrollment.getStudent().getFullName(),
                        enrollment.getStudent().getId(),
                        enrollment.getCourse().getTitle(),
                        java.time.temporal.ChronoUnit.DAYS.between(enrollment.getEnrolledAt(), LocalDateTime.now()),
                        String.format("%.1f", progressPct));
                reminderCount++;
            }
        }

        log.info("=== Reminder scheduler completed: {} students need follow-up ===", reminderCount);
    }
}
