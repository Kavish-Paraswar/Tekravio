package com.edutrack.controller;

import com.edutrack.domain.enums.Category;
import com.edutrack.domain.enums.Difficulty;
import com.edutrack.dto.request.CreateCourseRequest;
import com.edutrack.dto.request.CreateLessonRequest;
import com.edutrack.dto.request.CreateModuleRequest;
import com.edutrack.dto.request.CreateReviewRequest;
import com.edutrack.dto.response.*;
import com.edutrack.security.UserPrincipal;
import com.edutrack.service.CourseService;
import com.edutrack.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/courses")
@RequiredArgsConstructor
@Tag(name = "Courses", description = "Course management endpoints")
@SecurityRequirement(name = "bearerAuth")
public class CourseController {

    private final CourseService courseService;
    private final ReviewService reviewService;

    @PostMapping
    @Operation(summary = "Create a new course (INSTRUCTOR only)")
    public ResponseEntity<CourseResponse> createCourse(
            @Valid @RequestBody CreateCourseRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(courseService.createCourse(request, principal.getId()));
    }

    @PutMapping("/{id}/publish")
    @Operation(summary = "Publish a course (INSTRUCTOR only) — requires at least 1 module and 1 lesson")
    public ResponseEntity<CourseResponse> publishCourse(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(courseService.publishCourse(id, principal.getId()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get course details by ID (public)")
    public ResponseEntity<CourseResponse> getCourse(@PathVariable UUID id) {
        return ResponseEntity.ok(courseService.getCourseById(id));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a course (INSTRUCTOR only) — fails if enrollments exist")
    public ResponseEntity<Void> deleteCourse(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal principal) {
        courseService.deleteCourse(id, principal.getId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    @Operation(summary = "Search/filter published courses with pagination")
    public ResponseEntity<Page<CourseSummaryResponse>> searchCourses(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Category category,
            @RequestParam(required = false) Difficulty difficulty,
            @RequestParam(required = false) Boolean free,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(courseService.searchCourses(search, category, difficulty, free, page, size));
    }

    @GetMapping("/popular")
    @Operation(summary = "Get top N popular courses by enrollment count")
    public ResponseEntity<List<CourseSummaryResponse>> getPopularCourses(
            @RequestParam(defaultValue = "5") int limit) {
        return ResponseEntity.ok(courseService.getPopularCourses(limit));
    }

    @PostMapping("/{id}/modules")
    @Operation(summary = "Add a module to a course (INSTRUCTOR only)")
    public ResponseEntity<ModuleResponse> addModule(
            @PathVariable UUID id,
            @Valid @RequestBody CreateModuleRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(courseService.addModule(id, request, principal.getId()));
    }

    @PostMapping("/{id}/reviews")
    @Operation(summary = "Submit a review for a completed course (STUDENT only)")
    public ResponseEntity<ReviewResponse> createReview(
            @PathVariable UUID id,
            @Valid @RequestBody CreateReviewRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reviewService.createReview(id, principal.getId(), request));
    }
}
