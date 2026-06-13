package com.edutrack.service;

import com.edutrack.domain.entity.*;
import com.edutrack.domain.enums.*;
import com.edutrack.dto.request.CreateReviewRequest;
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
@DisplayName("ReviewService Tests")
class ReviewServiceTest {

    @Mock private ReviewRepository reviewRepository;
    @Mock private CourseRepository courseRepository;
    @Mock private UserRepository userRepository;
    @Mock private EnrollmentRepository enrollmentRepository;
    @Mock private EnrollmentService enrollmentService;

    @InjectMocks
    private ReviewService reviewService;

    private UUID studentId;
    private UUID courseId;
    private User student;
    private Course course;
    private Enrollment enrollment;

    @BeforeEach
    void setUp() {
        studentId = UUID.randomUUID();
        courseId = UUID.randomUUID();

        student = User.builder()
                .id(studentId)
                .firstName("Alice")
                .lastName("Smith")
                .role(Role.STUDENT)
                .build();

        User instructor = User.builder()
                .id(UUID.randomUUID())
                .firstName("Bob")
                .lastName("Jones")
                .role(Role.INSTRUCTOR)
                .build();

        course = Course.builder()
                .id(courseId)
                .title("Python 101")
                .published(true)
                .createdBy(instructor)
                .price(BigDecimal.ZERO)
                .build();

        enrollment = Enrollment.builder()
                .id(UUID.randomUUID())
                .student(student)
                .course(course)
                .certificateCode("CERT-ABC123") // completed
                .enrolledAt(LocalDateTime.now().minusDays(10))
                .build();
    }

    @Test
    @DisplayName("Should create review for completed course")
    void shouldCreateReviewForCompletedCourse() {
        when(courseRepository.findById(courseId)).thenReturn(Optional.of(course));
        when(enrollmentRepository.findByStudentIdAndCourseId(studentId, courseId))
                .thenReturn(Optional.of(enrollment));
        when(reviewRepository.existsByStudentIdAndCourseId(studentId, courseId)).thenReturn(false);
        when(userRepository.findById(studentId)).thenReturn(Optional.of(student));
        when(reviewRepository.save(any())).thenAnswer(inv -> {
            Review r = inv.getArgument(0);
            r.setId(UUID.randomUUID());
            return r;
        });

        CreateReviewRequest request = new CreateReviewRequest();
        request.setRating(5);
        request.setComment("Excellent course!");

        var response = reviewService.createReview(courseId, studentId, request);

        assertThat(response).isNotNull();
        assertThat(response.getRating()).isEqualTo(5);
        assertThat(response.getComment()).isEqualTo("Excellent course!");
    }

    @Test
    @DisplayName("Should throw DuplicateReviewException when student reviews same course twice")
    void shouldRejectDuplicateReview() {
        when(courseRepository.findById(courseId)).thenReturn(Optional.of(course));
        when(enrollmentRepository.findByStudentIdAndCourseId(studentId, courseId))
                .thenReturn(Optional.of(enrollment));
        when(reviewRepository.existsByStudentIdAndCourseId(studentId, courseId)).thenReturn(true);

        CreateReviewRequest request = new CreateReviewRequest();
        request.setRating(4);
        request.setComment("Second review!");

        assertThatThrownBy(() -> reviewService.createReview(courseId, studentId, request))
                .isInstanceOf(DuplicateReviewException.class)
                .hasMessageContaining("already submitted a review");
    }

    @Test
    @DisplayName("Should throw CourseNotCompletedException when course not completed")
    void shouldRejectReviewForIncompleteCourse() {
        // Enrollment without certificate code = not completed
        Enrollment incompleteEnrollment = Enrollment.builder()
                .id(UUID.randomUUID())
                .student(student)
                .course(course)
                .certificateCode(null) // not completed
                .enrolledAt(LocalDateTime.now().minusDays(5))
                .build();

        when(courseRepository.findById(courseId)).thenReturn(Optional.of(course));
        when(enrollmentRepository.findByStudentIdAndCourseId(studentId, courseId))
                .thenReturn(Optional.of(incompleteEnrollment));

        // Mock completion status to show not eligible
        com.edutrack.dto.response.CompletionStatusResponse notEligible =
                com.edutrack.dto.response.CompletionStatusResponse.builder()
                        .enrollmentId(incompleteEnrollment.getId())
                        .courseId(courseId)
                        .eligible(false)
                        .lessonsComplete(false)
                        .quizzesPassed(false)
                        .build();

        when(enrollmentService.getCompletionStatus(incompleteEnrollment.getId(), studentId))
                .thenReturn(notEligible);

        CreateReviewRequest request = new CreateReviewRequest();
        request.setRating(3);

        assertThatThrownBy(() -> reviewService.createReview(courseId, studentId, request))
                .isInstanceOf(CourseNotCompletedException.class)
                .hasMessageContaining("complete the course");
    }

    @Test
    @DisplayName("Should throw NotEnrolledException when student not enrolled")
    void shouldRejectReviewWhenNotEnrolled() {
        when(courseRepository.findById(courseId)).thenReturn(Optional.of(course));
        when(enrollmentRepository.findByStudentIdAndCourseId(studentId, courseId))
                .thenReturn(Optional.empty());

        CreateReviewRequest request = new CreateReviewRequest();
        request.setRating(5);

        assertThatThrownBy(() -> reviewService.createReview(courseId, studentId, request))
                .isInstanceOf(NotEnrolledException.class);
    }
}
