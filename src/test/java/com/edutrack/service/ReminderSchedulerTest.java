package com.edutrack.service;

import com.edutrack.domain.entity.*;
import com.edutrack.domain.enums.*;
import com.edutrack.repository.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ReminderScheduler Selection Logic Tests")
class ReminderSchedulerTest {

    @Mock private EnrollmentRepository enrollmentRepository;
    @Mock private LessonRepository lessonRepository;
    @Mock private LessonProgressRepository lessonProgressRepository;

    private com.edutrack.scheduler.ReminderScheduler scheduler;

    @BeforeEach
    void setUp() {
        scheduler = new com.edutrack.scheduler.ReminderScheduler(
                enrollmentRepository, lessonRepository, lessonProgressRepository);
    }

    @Test
    @DisplayName("Should select enrollments older than 7 days with < 10% progress")
    void shouldIdentifyStaleEnrollmentsWithLowProgress() {
        // This test verifies the query parameters used
        // (The actual scheduler logic delegates to repository)
        LocalDateTime cutoff = LocalDateTime.now().minusDays(7);

        User student = User.builder()
                .id(UUID.randomUUID())
                .firstName("Lazy")
                .lastName("Student")
                .role(Role.STUDENT)
                .build();

        User instructor = User.builder()
                .id(UUID.randomUUID()).role(Role.INSTRUCTOR).build();

        Course course = Course.builder()
                .id(UUID.randomUUID())
                .title("Slow Course")
                .createdBy(instructor)
                .price(BigDecimal.ZERO)
                .build();

        Enrollment staleEnrollment = Enrollment.builder()
                .id(UUID.randomUUID())
                .student(student)
                .course(course)
                .enrolledAt(LocalDateTime.now().minusDays(10))
                .build();

        List<Lesson> lessons = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            lessons.add(Lesson.builder().id(UUID.randomUUID()).build());
        }

        when(enrollmentRepository.findEnrollmentsOlderThan(any()))
                .thenReturn(List.of(staleEnrollment));
        when(lessonRepository.findAllByCourseIdOrdered(any())).thenReturn(lessons);
        // 0 of 20 completed = 0% progress -> should be selected
        when(lessonProgressRepository.countCompletedByEnrollmentId(any())).thenReturn(0L);

        // Run the scheduler
        scheduler.sendProgressReminders();

        // Verify we queried with correct cutoff (7 days ago)
        verify(enrollmentRepository).findEnrollmentsOlderThan(argThat(dt ->
                dt.isBefore(LocalDateTime.now().minusDays(6)) &&
                dt.isAfter(LocalDateTime.now().minusDays(8))
        ));
    }

    @Test
    @DisplayName("Should skip completed courses (those with certificate code)")
    void shouldSkipCompletedCourses() {
        User student = User.builder()
                .id(UUID.randomUUID())
                .firstName("Done")
                .lastName("Student")
                .role(Role.STUDENT)
                .build();

        User instructor = User.builder()
                .id(UUID.randomUUID()).role(Role.INSTRUCTOR).build();

        Course course = Course.builder()
                .id(UUID.randomUUID()).title("Done Course")
                .createdBy(instructor).price(BigDecimal.ZERO).build();

        Enrollment completedEnrollment = Enrollment.builder()
                .id(UUID.randomUUID())
                .student(student)
                .course(course)
                .enrolledAt(LocalDateTime.now().minusDays(10))
                .certificateCode("CERT-DONE-123") // Already completed!
                .build();

        when(enrollmentRepository.findEnrollmentsOlderThan(any()))
                .thenReturn(List.of(completedEnrollment));

        scheduler.sendProgressReminders();

        // Should not check progress for completed courses
        verify(lessonRepository, never()).findAllByCourseIdOrdered(any());
    }
}
