package com.edutrack.controller;

import com.edutrack.dto.request.ArticleOpenRequest;
import com.edutrack.dto.request.WatchProgressRequest;
import com.edutrack.dto.response.LessonProgressResponse;
import com.edutrack.dto.response.WatchProgressResponse;
import com.edutrack.security.UserPrincipal;
import com.edutrack.service.EnrollmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/progress")
@RequiredArgsConstructor
@Tag(name = "Progress", description = "Lesson progress tracking (STUDENT only)")
@SecurityRequirement(name = "bearerAuth")
public class ProgressController {

    private final EnrollmentService enrollmentService;

    /**
     * Reports video watch progress. Must be called before markLessonComplete for VIDEO lessons.
     * VIDEO lesson cannot be marked complete until watchPercentage >= 80%.
     */
    @PostMapping("/lessons/{lessonId}/watch")
    @Operation(summary = "Report video watch progress — VIDEO lesson requires >= 80% watched to unlock completion")
    public ResponseEntity<WatchProgressResponse> reportWatchProgress(
            @PathVariable UUID lessonId,
            @Valid @RequestBody WatchProgressRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(
                enrollmentService.reportWatchProgress(lessonId, principal.getId(), request));
    }

    /**
     * Records when a student opens an article. Must be called before markLessonComplete for ARTICLE lessons.
     * ARTICLE lesson requires minimum 2 minutes of read time before completion.
     */
    @PostMapping("/lessons/{lessonId}/open")
    @Operation(summary = "Mark article as opened — ARTICLE lesson requires 2+ minutes before completion is allowed")
    public ResponseEntity<WatchProgressResponse> openArticle(
            @PathVariable UUID lessonId,
            @RequestBody(required = false) ArticleOpenRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(enrollmentService.openArticle(lessonId, principal.getId()));
    }

    /**
     * Marks a lesson as complete.
     * <ul>
     *   <li>VIDEO: requires watchPercentage >= 80% (call /watch first)</li>
     *   <li>ARTICLE: requires article opened >= 2 minutes ago (call /open first)</li>
     *   <li>QUIZ: no additional gate</li>
     *   <li>Idempotent: calling twice returns 200 OK with existing state — no duplicate saves</li>
     * </ul>
     */
    @PostMapping("/lessons/{lessonId}/complete")
    @Operation(summary = "Mark lesson complete (idempotent — safe to call multiple times, always returns 200 OK)")
    public ResponseEntity<LessonProgressResponse> markLessonComplete(
            @PathVariable UUID lessonId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(enrollmentService.markLessonComplete(lessonId, principal.getId()));
    }
}
