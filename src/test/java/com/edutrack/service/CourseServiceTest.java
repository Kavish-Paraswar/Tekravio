package com.edutrack.service;

import com.edutrack.domain.entity.*;
import com.edutrack.domain.enums.*;
import com.edutrack.dto.request.CreateCourseRequest;
import com.edutrack.exception.*;
import com.edutrack.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("CourseService Tests")
class CourseServiceTest {

    @Mock private CourseRepository courseRepository;
    @Mock private ModuleRepository moduleRepository;
    @Mock private LessonRepository lessonRepository;
    @Mock private EnrollmentRepository enrollmentRepository;
    @Mock private ReviewRepository reviewRepository;
    @Mock private UserRepository userRepository;

    @InjectMocks
    private CourseService courseService;

    private User instructor;
    private Course course;
    private UUID instructorId;
    private UUID courseId;

    @BeforeEach
    void setUp() {
        instructorId = UUID.randomUUID();
        courseId = UUID.randomUUID();

        instructor = User.builder()
                .id(instructorId)
                .firstName("John")
                .lastName("Doe")
                .email("instructor@test.com")
                .role(Role.INSTRUCTOR)
                .build();

        course = Course.builder()
                .id(courseId)
                .title("Java Fundamentals")
                .description("Learn Java from scratch")
                .category(Category.PROGRAMMING)
                .difficulty(Difficulty.BEGINNER)
                .price(BigDecimal.valueOf(49.99))
                .createdBy(instructor)
                .modules(new ArrayList<>())
                .enrollments(new ArrayList<>())
                .reviews(new ArrayList<>())
                .build();
    }

    @Test
    @DisplayName("Should create course successfully")
    void shouldCreateCourseSuccessfully() {
        CreateCourseRequest request = new CreateCourseRequest();
        request.setTitle("Java Fundamentals");
        request.setDescription("A great course");
        request.setCategory(Category.PROGRAMMING);
        request.setDifficulty(Difficulty.BEGINNER);
        request.setPrice(BigDecimal.valueOf(49.99));

        when(userRepository.findById(instructorId)).thenReturn(Optional.of(instructor));
        when(courseRepository.save(any(Course.class))).thenReturn(course);
        when(enrollmentRepository.countByCourseId(any())).thenReturn(0L);
        when(reviewRepository.findAverageRatingByCourseId(any())).thenReturn(null);

        var response = courseService.createCourse(request, instructorId);

        assertThat(response).isNotNull();
        assertThat(response.getTitle()).isEqualTo("Java Fundamentals");
        verify(courseRepository).save(any(Course.class));
    }

    @Test
    @DisplayName("Should throw CourseNotReadyToPublishException when course has no modules")
    void shouldRejectPublishWhenNoModules() {
        course.setModules(new ArrayList<>());

        when(courseRepository.findById(courseId)).thenReturn(Optional.of(course));

        assertThatThrownBy(() -> courseService.publishCourse(courseId, instructorId))
                .isInstanceOf(CourseNotReadyToPublishException.class)
                .hasMessageContaining("at least 1 module");
    }

    @Test
    @DisplayName("Should throw CourseNotReadyToPublishException when course has modules but no lessons")
    void shouldRejectPublishWhenNoLessons() {
        Module module = Module.builder()
                .id(UUID.randomUUID())
                .title("Module 1")
                .lessons(new ArrayList<>()) // no lessons
                .course(course)
                .build();
        course.setModules(List.of(module));

        when(courseRepository.findById(courseId)).thenReturn(Optional.of(course));

        assertThatThrownBy(() -> courseService.publishCourse(courseId, instructorId))
                .isInstanceOf(CourseNotReadyToPublishException.class)
                .hasMessageContaining("at least 1 lesson");
    }

    @Test
    @DisplayName("Should publish course when it has at least 1 module and 1 lesson")
    void shouldPublishCourseSuccessfully() {
        Lesson lesson = Lesson.builder()
                .id(UUID.randomUUID())
                .title("Lesson 1")
                .type(LessonType.VIDEO)
                .lessonOrder(1)
                .build();
        Module module = Module.builder()
                .id(UUID.randomUUID())
                .title("Module 1")
                .lessons(List.of(lesson))
                .course(course)
                .build();
        course.setModules(List.of(module));

        when(courseRepository.findById(courseId)).thenReturn(Optional.of(course));
        when(courseRepository.save(any(Course.class))).thenReturn(course);
        when(enrollmentRepository.countByCourseId(any())).thenReturn(0L);
        when(reviewRepository.findAverageRatingByCourseId(any())).thenReturn(null);

        var response = courseService.publishCourse(courseId, instructorId);

        assertThat(response).isNotNull();
        verify(courseRepository).save(argThat(c -> c.isPublished()));
    }

    @Test
    @DisplayName("Should throw CourseHasEnrollmentsException when deleting course with enrollments")
    void shouldRejectDeleteWhenEnrollmentsExist() {
        when(courseRepository.findById(courseId)).thenReturn(Optional.of(course));
        when(enrollmentRepository.countByCourseId(courseId)).thenReturn(5L);

        assertThatThrownBy(() -> courseService.deleteCourse(courseId, instructorId))
                .isInstanceOf(CourseHasEnrollmentsException.class)
                .hasMessageContaining("5 active enrollments");
    }

    @Test
    @DisplayName("Should delete course successfully when no enrollments")
    void shouldDeleteCourseSuccessfully() {
        when(courseRepository.findById(courseId)).thenReturn(Optional.of(course));
        when(enrollmentRepository.countByCourseId(courseId)).thenReturn(0L);

        courseService.deleteCourse(courseId, instructorId);

        verify(courseRepository).delete(course);
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException for non-existent course")
    void shouldThrowNotFoundForMissingCourse() {
        when(courseRepository.findById(any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> courseService.getCourseById(UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
