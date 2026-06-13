package com.edutrack.service;

import com.edutrack.domain.entity.*;
import com.edutrack.domain.enums.Category;
import com.edutrack.domain.enums.Difficulty;
import com.edutrack.dto.request.CreateCourseRequest;
import com.edutrack.dto.request.CreateModuleRequest;
import com.edutrack.dto.request.CreateLessonRequest;
import com.edutrack.dto.response.*;
import com.edutrack.exception.*;
import com.edutrack.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CourseService {

    private final CourseRepository courseRepository;
    private final ModuleRepository moduleRepository;
    private final LessonRepository lessonRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final ReviewRepository reviewRepository;
    private final UserRepository userRepository;

    @Transactional
    public CourseResponse createCourse(CreateCourseRequest request, UUID instructorId) {
        User instructor = userRepository.findById(instructorId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", instructorId));

        Course course = Course.builder()
                .title(request.getTitle())
                .description(request.getDescription())
                .thumbnailUrl(request.getThumbnailUrl())
                .category(request.getCategory())
                .difficulty(request.getDifficulty())
                .price(request.getPrice())
                .createdBy(instructor)
                .build();

        Course saved = courseRepository.save(course);
        return mapToCourseResponse(saved);
    }

    @Transactional
    public CourseResponse publishCourse(UUID courseId, UUID instructorId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course", "id", courseId));

        if (!course.getCreatedBy().getId().equals(instructorId)) {
            throw new AccessDeniedException("You are not the owner of this course");
        }

        // Business rule: must have at least 1 module
        if (course.getModules().isEmpty()) {
            throw new CoursePublishValidationException(
                    "Course cannot be published: it must have at least 1 module.");
        }

        // Business rule: must have at least 1 lesson across all modules
        long totalLessons = course.getModules().stream()
                .mapToLong(m -> m.getLessons().size())
                .sum();

        if (totalLessons < 1) {
            throw new CoursePublishValidationException(
                    "Course cannot be published: it must have at least 1 lesson total.");
        }

        course.setPublished(true);
        return mapToCourseResponse(courseRepository.save(course));
    }

    @Transactional(readOnly = true)
    public CourseResponse getCourseById(UUID courseId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course", "id", courseId));
        return mapToCourseResponse(course);
    }

    @Transactional
    public void deleteCourse(UUID courseId, UUID instructorId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course", "id", courseId));

        if (!course.getCreatedBy().getId().equals(instructorId)) {
            throw new AccessDeniedException("You are not the owner of this course");
        }

        // Business rule: cannot delete if enrollments exist
        long enrollmentCount = enrollmentRepository.countByCourseId(courseId);
        if (enrollmentCount > 0) {
            throw new CourseHasEnrollmentsException(
                    "Cannot delete course '" + course.getTitle() + "': it has " + enrollmentCount + " active enrollments.");
        }

        courseRepository.delete(course);
    }

    /**
     * Searches published courses using JPA Specification.
     * Supports all combinations of filters: search, category, difficulty, free.
     * Each filter is independently optional — null values are skipped.
     */
    @Transactional(readOnly = true)
    public Page<CourseSummaryResponse> searchCourses(String search, Category category,
                                                      Difficulty difficulty, Boolean free,
                                                      int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        // JPA Specification supports all combinations cleanly (search only, category only, all combined, etc.)
        Page<Course> courses = courseRepository.findAll(
                CourseSpecification.withFilters(search, category, difficulty, free), pageable);

        return courses.map(course -> {
            long enrollmentCount = enrollmentRepository.countByCourseId(course.getId());
            Double avgRating = reviewRepository.findAverageRatingByCourseId(course.getId());
            return CourseSummaryResponse.builder()
                    .id(course.getId())
                    .title(course.getTitle())
                    .thumbnailUrl(course.getThumbnailUrl())
                    .instructorName(course.getCreatedBy().getFullName())
                    .price(course.getPrice())
                    .enrollmentCount(enrollmentCount)
                    .averageRating(avgRating)
                    .difficulty(course.getDifficulty())
                    .category(course.getCategory())
                    .build();
        });
    }

    @Transactional(readOnly = true)
    public List<CourseSummaryResponse> getPopularCourses(int limit) {
        Pageable pageable = PageRequest.of(0, limit);
        List<Course> courses = courseRepository.findPopularCourses(pageable);

        return courses.stream().map(course -> {
            long enrollmentCount = enrollmentRepository.countByCourseId(course.getId());
            Double avgRating = reviewRepository.findAverageRatingByCourseId(course.getId());
            return CourseSummaryResponse.builder()
                    .id(course.getId())
                    .title(course.getTitle())
                    .thumbnailUrl(course.getThumbnailUrl())
                    .instructorName(course.getCreatedBy().getFullName())
                    .price(course.getPrice())
                    .enrollmentCount(enrollmentCount)
                    .averageRating(avgRating)
                    .difficulty(course.getDifficulty())
                    .category(course.getCategory())
                    .build();
        }).collect(Collectors.toList());
    }

    @Transactional
    public ModuleResponse addModule(UUID courseId, CreateModuleRequest request, UUID instructorId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course", "id", courseId));

        if (!course.getCreatedBy().getId().equals(instructorId)) {
            throw new AccessDeniedException("You are not the owner of this course");
        }

        Module module = Module.builder()
                .title(request.getTitle())
                .description(request.getDescription())
                .moduleOrder(request.getModuleOrder())
                .course(course)
                .build();

        Module saved = moduleRepository.save(module);
        return mapToModuleResponse(saved);
    }

    @Transactional
    public LessonResponse addLesson(UUID moduleId, CreateLessonRequest request, UUID instructorId) {
        Module module = moduleRepository.findById(moduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Module", "id", moduleId));

        if (!module.getCourse().getCreatedBy().getId().equals(instructorId)) {
            throw new AccessDeniedException("You are not the owner of this course");
        }

        Lesson lesson = Lesson.builder()
                .title(request.getTitle())
                .contentUrl(request.getContentUrl())
                .durationMinutes(request.getDurationMinutes())
                .lessonOrder(request.getLessonOrder())
                .type(request.getType())
                .module(module)
                .build();

        Lesson saved = lessonRepository.save(lesson);
        return mapToLessonResponse(saved);
    }

    @Transactional
    public void deleteLesson(UUID lessonId, UUID instructorId) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new ResourceNotFoundException("Lesson", "id", lessonId));

        if (!lesson.getModule().getCourse().getCreatedBy().getId().equals(instructorId)) {
            throw new AccessDeniedException("You are not the owner of this lesson");
        }

        // Business rule: cannot delete if student has progress
        long progressCount = lessonRepository.countCompletedProgressByLessonId(lessonId);
        if (progressCount > 0) {
            throw new LessonInUseException(
                    "Cannot delete lesson '" + lesson.getTitle() + "': " + progressCount + " student(s) have progress on it.");
        }

        lessonRepository.delete(lesson);
    }

    public CourseResponse mapToCourseResponse(Course course) {
        long enrollmentCount = enrollmentRepository.countByCourseId(course.getId());
        Double avgRating = reviewRepository.findAverageRatingByCourseId(course.getId());

        List<ModuleResponse> moduleResponses = course.getModules().stream()
                .map(this::mapToModuleResponse)
                .collect(Collectors.toList());

        return CourseResponse.builder()
                .id(course.getId())
                .title(course.getTitle())
                .description(course.getDescription())
                .thumbnailUrl(course.getThumbnailUrl())
                .category(course.getCategory())
                .difficulty(course.getDifficulty())
                .price(course.getPrice())
                .published(course.isPublished())
                .instructorName(course.getCreatedBy().getFullName())
                .instructorId(course.getCreatedBy().getId())
                .enrollmentCount(enrollmentCount)
                .averageRating(avgRating)
                .totalModules(course.getModules().size())
                .createdAt(course.getCreatedAt())
                .modules(moduleResponses)
                .build();
    }

    public ModuleResponse mapToModuleResponse(Module module) {
        List<LessonResponse> lessonResponses = module.getLessons().stream()
                .map(this::mapToLessonResponse)
                .collect(Collectors.toList());

        return ModuleResponse.builder()
                .id(module.getId())
                .title(module.getTitle())
                .description(module.getDescription())
                .moduleOrder(module.getModuleOrder())
                .lessons(lessonResponses)
                .createdAt(module.getCreatedAt())
                .build();
    }

    public LessonResponse mapToLessonResponse(Lesson lesson) {
        return LessonResponse.builder()
                .id(lesson.getId())
                .title(lesson.getTitle())
                .contentUrl(lesson.getContentUrl())
                .durationMinutes(lesson.getDurationMinutes())
                .lessonOrder(lesson.getLessonOrder())
                .type(lesson.getType())
                .createdAt(lesson.getCreatedAt())
                .build();
    }

}
