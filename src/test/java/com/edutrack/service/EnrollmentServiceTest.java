package com.edutrack.service;

import com.edutrack.domain.entity.*;
import com.edutrack.domain.enums.*;
import com.edutrack.dto.request.WatchProgressRequest;
import com.edutrack.dto.response.*;
import com.edutrack.exception.*;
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
@DisplayName("EnrollmentService — Lesson Consumption Validation Tests")
class EnrollmentServiceTest {

    @Mock private EnrollmentRepository enrollmentRepository;
    @Mock private CourseRepository courseRepository;
    @Mock private UserRepository userRepository;
    @Mock private LessonRepository lessonRepository;
    @Mock private LessonProgressRepository lessonProgressRepository;
    @Mock private CompletionEligibilityService completionEligibilityService;

    @InjectMocks
    private EnrollmentService enrollmentService;

    private User student;
    private Course course;
    private UUID studentId;
    private UUID courseId;
    private UUID enrollmentId;
    private Enrollment enrollment;
    private Module module;

    @BeforeEach
    void setUp() {
        studentId = UUID.randomUUID();
        courseId = UUID.randomUUID();
        enrollmentId = UUID.randomUUID();

        student = User.builder()
                .id(studentId).firstName("Alice").lastName("Smith").role(Role.STUDENT).build();

        User instructor = User.builder()
                .id(UUID.randomUUID()).firstName("Bob").lastName("Jones").role(Role.INSTRUCTOR).build();

        course = Course.builder()
                .id(courseId).title("Python 101").published(true)
                .createdBy(instructor).price(BigDecimal.ZERO).modules(new ArrayList<>()).build();

        module = Module.builder()
                .id(UUID.randomUUID()).title("Mod 1").course(course).build();

        enrollment = Enrollment.builder()
                .id(enrollmentId).student(student).course(course)
                .enrolledAt(LocalDateTime.now()).build();
    }

    // ─── Enrollment Rules ─────────────────────────────────────────────────────

    @Test
    @DisplayName("Should enroll student in published course successfully")
    void shouldEnrollStudentSuccessfully() {
        when(courseRepository.findById(courseId)).thenReturn(Optional.of(course));
        when(enrollmentRepository.existsByStudentIdAndCourseId(studentId, courseId)).thenReturn(false);
        when(userRepository.findById(studentId)).thenReturn(Optional.of(student));
        when(enrollmentRepository.save(any())).thenReturn(enrollment);

        var response = enrollmentService.enrollStudent(studentId, courseId);

        assertThat(response).isNotNull();
        assertThat(response.getCourseId()).isEqualTo(courseId);
    }

    @Test
    @DisplayName("Should throw AlreadyEnrolledException on duplicate enrollment")
    void shouldRejectDuplicateEnrollment() {
        when(courseRepository.findById(courseId)).thenReturn(Optional.of(course));
        when(enrollmentRepository.existsByStudentIdAndCourseId(studentId, courseId)).thenReturn(true);

        assertThatThrownBy(() -> enrollmentService.enrollStudent(studentId, courseId))
                .isInstanceOf(AlreadyEnrolledException.class)
                .hasMessageContaining("already enrolled");
    }

    @Test
    @DisplayName("Should throw CourseNotPublishedException for unpublished course")
    void shouldRejectEnrollmentInUnpublishedCourse() {
        course.setPublished(false);
        when(courseRepository.findById(courseId)).thenReturn(Optional.of(course));

        assertThatThrownBy(() -> enrollmentService.enrollStudent(studentId, courseId))
                .isInstanceOf(CourseNotPublishedException.class);
    }

    // ─── VIDEO Lesson Watch Gate ──────────────────────────────────────────────

    @Test
    @DisplayName("VIDEO lesson: should throw UnauthorizedLessonCompletionException if watch < 80%")
    void shouldBlockVideoCompletionWhenWatchBelowThreshold() {
        UUID lessonId = UUID.randomUUID();
        Lesson videoLesson = Lesson.builder()
                .id(lessonId).title("Intro Video").type(LessonType.VIDEO)
                .module(module).build();

        LessonProgress progressWithLowWatch = LessonProgress.builder()
                .id(UUID.randomUUID()).enrollment(enrollment).lesson(videoLesson)
                .watchPercentage(60.0).watchedMinutes(5)  // 60% — below 80% threshold
                .build();

        when(lessonRepository.findById(lessonId)).thenReturn(Optional.of(videoLesson));
        when(enrollmentRepository.findByStudentIdAndCourseId(studentId, courseId))
                .thenReturn(Optional.of(enrollment));
        when(lessonProgressRepository.findByEnrollmentIdAndLessonId(enrollmentId, lessonId))
                .thenReturn(Optional.of(progressWithLowWatch));

        assertThatThrownBy(() -> enrollmentService.markLessonComplete(lessonId, studentId))
                .isInstanceOf(UnauthorizedLessonCompletionException.class)
                .hasMessageContaining("60.0%")
                .hasMessageContaining("80%");
    }

    @Test
    @DisplayName("VIDEO lesson: should allow completion when watchPercentage >= 80%")
    void shouldAllowVideoCompletionWhenWatchAboveThreshold() {
        UUID lessonId = UUID.randomUUID();
        Lesson videoLesson = Lesson.builder()
                .id(lessonId).title("Intro Video").type(LessonType.VIDEO).module(module).build();

        LessonProgress progressWithSufficientWatch = LessonProgress.builder()
                .id(UUID.randomUUID()).enrollment(enrollment).lesson(videoLesson)
                .watchPercentage(85.0).watchedMinutes(10)  // 85% — above threshold
                .build();

        when(lessonRepository.findById(lessonId)).thenReturn(Optional.of(videoLesson));
        when(enrollmentRepository.findByStudentIdAndCourseId(studentId, courseId))
                .thenReturn(Optional.of(enrollment));
        when(lessonProgressRepository.findByEnrollmentIdAndLessonId(enrollmentId, lessonId))
                .thenReturn(Optional.of(progressWithSufficientWatch));
        when(lessonProgressRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(enrollmentRepository.save(any())).thenReturn(enrollment);

        var response = enrollmentService.markLessonComplete(lessonId, studentId);

        assertThat(response.isCompleted()).isTrue();
        verify(lessonProgressRepository).save(any(LessonProgress.class));
    }

    @Test
    @DisplayName("VIDEO lesson: no progress record at all should block completion")
    void shouldBlockVideoCompletionWhenNoProgressRecord() {
        UUID lessonId = UUID.randomUUID();
        Lesson videoLesson = Lesson.builder()
                .id(lessonId).title("Unwatched Video").type(LessonType.VIDEO).module(module).build();

        when(lessonRepository.findById(lessonId)).thenReturn(Optional.of(videoLesson));
        when(enrollmentRepository.findByStudentIdAndCourseId(studentId, courseId))
                .thenReturn(Optional.of(enrollment));
        when(lessonProgressRepository.findByEnrollmentIdAndLessonId(enrollmentId, lessonId))
                .thenReturn(Optional.empty());  // No record = 0% watched

        assertThatThrownBy(() -> enrollmentService.markLessonComplete(lessonId, studentId))
                .isInstanceOf(UnauthorizedLessonCompletionException.class)
                .hasMessageContaining("0.0%");
    }

    // ─── ARTICLE Read Time Gate ───────────────────────────────────────────────

    @Test
    @DisplayName("ARTICLE lesson: should block completion if not opened")
    void shouldBlockArticleCompletionWhenNotOpened() {
        UUID lessonId = UUID.randomUUID();
        Lesson articleLesson = Lesson.builder()
                .id(lessonId).title("Article").type(LessonType.ARTICLE).module(module).build();

        when(lessonRepository.findById(lessonId)).thenReturn(Optional.of(articleLesson));
        when(enrollmentRepository.findByStudentIdAndCourseId(studentId, courseId))
                .thenReturn(Optional.of(enrollment));
        when(lessonProgressRepository.findByEnrollmentIdAndLessonId(enrollmentId, lessonId))
                .thenReturn(Optional.empty());  // Never opened

        assertThatThrownBy(() -> enrollmentService.markLessonComplete(lessonId, studentId))
                .isInstanceOf(UnauthorizedLessonCompletionException.class)
                .hasMessageContaining("open it first");
    }

    @Test
    @DisplayName("ARTICLE lesson: should block completion if opened less than 2 minutes ago")
    void shouldBlockArticleCompletionWhenOpenedTooRecently() {
        UUID lessonId = UUID.randomUUID();
        Lesson articleLesson = Lesson.builder()
                .id(lessonId).title("Article").type(LessonType.ARTICLE).module(module).build();

        LessonProgress tooRecentProgress = LessonProgress.builder()
                .id(UUID.randomUUID()).enrollment(enrollment).lesson(articleLesson)
                .articleOpenedAt(LocalDateTime.now().minusSeconds(30))  // Only 30 seconds ago
                .build();

        when(lessonRepository.findById(lessonId)).thenReturn(Optional.of(articleLesson));
        when(enrollmentRepository.findByStudentIdAndCourseId(studentId, courseId))
                .thenReturn(Optional.of(enrollment));
        when(lessonProgressRepository.findByEnrollmentIdAndLessonId(enrollmentId, lessonId))
                .thenReturn(Optional.of(tooRecentProgress));

        assertThatThrownBy(() -> enrollmentService.markLessonComplete(lessonId, studentId))
                .isInstanceOf(UnauthorizedLessonCompletionException.class)
                .hasMessageContaining("minimum read time");
    }

    @Test
    @DisplayName("ARTICLE lesson: should allow completion after 2+ minutes of reading")
    void shouldAllowArticleCompletionAfterMinReadTime() {
        UUID lessonId = UUID.randomUUID();
        Lesson articleLesson = Lesson.builder()
                .id(lessonId).title("Article").type(LessonType.ARTICLE).module(module).build();

        LessonProgress sufficientProgress = LessonProgress.builder()
                .id(UUID.randomUUID()).enrollment(enrollment).lesson(articleLesson)
                .articleOpenedAt(LocalDateTime.now().minusMinutes(5))  // 5 minutes ago
                .build();

        when(lessonRepository.findById(lessonId)).thenReturn(Optional.of(articleLesson));
        when(enrollmentRepository.findByStudentIdAndCourseId(studentId, courseId))
                .thenReturn(Optional.of(enrollment));
        when(lessonProgressRepository.findByEnrollmentIdAndLessonId(enrollmentId, lessonId))
                .thenReturn(Optional.of(sufficientProgress));
        when(lessonProgressRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(enrollmentRepository.save(any())).thenReturn(enrollment);

        var response = enrollmentService.markLessonComplete(lessonId, studentId);

        assertThat(response.isCompleted()).isTrue();
    }

    // ─── Idempotency ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("Lesson completion is idempotent — second call returns 200 OK without saving")
    void lessonCompletionIsIdempotent() {
        UUID lessonId = UUID.randomUUID();
        Lesson videoLesson = Lesson.builder()
                .id(lessonId).title("Video").type(LessonType.VIDEO).module(module).build();

        LessonProgress alreadyComplete = LessonProgress.builder()
                .id(UUID.randomUUID()).enrollment(enrollment).lesson(videoLesson)
                .completed(true).completedAt(LocalDateTime.now().minusHours(1))
                .watchPercentage(90.0)
                .build();

        when(lessonRepository.findById(lessonId)).thenReturn(Optional.of(videoLesson));
        when(enrollmentRepository.findByStudentIdAndCourseId(studentId, courseId))
                .thenReturn(Optional.of(enrollment));
        when(lessonProgressRepository.findByEnrollmentIdAndLessonId(enrollmentId, lessonId))
                .thenReturn(Optional.of(alreadyComplete));

        // Second call — should not save
        var response = enrollmentService.markLessonComplete(lessonId, studentId);

        assertThat(response.isCompleted()).isTrue();
        // Critical: save must NOT be called — idempotent, no double-write
        verify(lessonProgressRepository, never()).save(any());
        verify(enrollmentRepository, never()).save(any());
    }

    @Test
    @DisplayName("Watch progress update should only advance forward, never regress")
    void watchProgressShouldOnlyAdvanceForward() {
        UUID lessonId = UUID.randomUUID();
        Lesson videoLesson = Lesson.builder()
                .id(lessonId).title("Video").type(LessonType.VIDEO).module(module).build();

        LessonProgress existingProgress = LessonProgress.builder()
                .id(UUID.randomUUID()).enrollment(enrollment).lesson(videoLesson)
                .watchPercentage(70.0).watchedMinutes(8)
                .build();

        when(lessonRepository.findById(lessonId)).thenReturn(Optional.of(videoLesson));
        when(enrollmentRepository.findByStudentIdAndCourseId(studentId, courseId))
                .thenReturn(Optional.of(enrollment));
        when(lessonProgressRepository.findByEnrollmentIdAndLessonId(enrollmentId, lessonId))
                .thenReturn(Optional.of(existingProgress));
        when(lessonProgressRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(enrollmentRepository.save(any())).thenReturn(enrollment);

        // Attempt to regress to 50% — should be ignored
        WatchProgressRequest request = new WatchProgressRequest();
        request.setWatchPercentage(50.0);  // lower than current 70%
        request.setWatchedMinutes(5);      // lower than current 8

        var response = enrollmentService.reportWatchProgress(lessonId, studentId, request);

        // Should retain the higher value
        assertThat(response.getWatchPercentage()).isEqualTo(70.0);
        assertThat(response.getWatchedMinutes()).isEqualTo(8);
    }

    @Test
    @DisplayName("Should throw NotEnrolledException when marking progress without enrollment")
    void shouldRejectProgressWithoutEnrollment() {
        UUID lessonId = UUID.randomUUID();
        Lesson lesson = Lesson.builder()
                .id(lessonId).title("Lesson").type(LessonType.VIDEO).module(module).build();

        when(lessonRepository.findById(lessonId)).thenReturn(Optional.of(lesson));
        when(enrollmentRepository.findByStudentIdAndCourseId(studentId, courseId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> enrollmentService.markLessonComplete(lessonId, studentId))
                .isInstanceOf(NotEnrolledException.class);
    }
}
