package com.edutrack.service;

import com.edutrack.domain.entity.*;
import com.edutrack.dto.request.CreateReviewRequest;
import com.edutrack.dto.response.ReviewResponse;
import com.edutrack.exception.*;
import com.edutrack.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final CourseRepository courseRepository;
    private final UserRepository userRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final CompletionEligibilityService completionEligibilityService;

    /**
     * Creates a review for a course.
     *
     * <strong>Business rules enforced in service layer:</strong>
     * <ol>
     *   <li>Student must be enrolled in the course.</li>
     *   <li>Student must be fully eligible (all lessons complete, all quizzes passed).</li>
     *   <li>Only one review per student per course allowed.</li>
     * </ol>
     */
    @Transactional
    public ReviewResponse createReview(UUID courseId, UUID studentId, CreateReviewRequest request) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course", "id", courseId));

        // Rule 1: student must be enrolled
        Enrollment enrollment = enrollmentRepository.findByStudentIdAndCourseId(studentId, courseId)
                .orElseThrow(() -> new NotEnrolledException(
                        "You must be enrolled in this course to leave a review."));

        // Rule 2: student must have completed the course (all lessons + all quizzes)
        // Uses read-only isEligible — no certificate generation side-effect here.
        boolean eligible = completionEligibilityService.isEligible(
                enrollment.getId(), courseId, studentId);

        if (!eligible) {
            throw new CourseNotCompletedException(
                    "You must complete all lessons and pass all quizzes before leaving a review. " +
                    "Check your completion status at GET /api/enrollments/{id}/completion-status.");
        }

        // Rule 3: one review per student per course
        if (reviewRepository.existsByStudentIdAndCourseId(studentId, courseId)) {
            throw new DuplicateReviewException(
                    "You have already submitted a review for course '" + course.getTitle() + "'.");
        }

        User student = userRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", studentId));

        Review review = Review.builder()
                .student(student)
                .course(course)
                .rating(request.getRating())
                .comment(request.getComment())
                .build();

        Review saved = reviewRepository.save(review);

        return ReviewResponse.builder()
                .id(saved.getId())
                .courseId(courseId)
                .studentId(studentId)
                .studentName(student.getFullName())
                .rating(saved.getRating())
                .comment(saved.getComment())
                .createdAt(saved.getCreatedAt())
                .build();
    }
}
