package com.edutrack.controller;

import com.edutrack.service.CourseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.edutrack.security.UserPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/lessons")
@RequiredArgsConstructor
@Tag(name = "Lessons", description = "Lesson management (INSTRUCTOR only)")
@SecurityRequirement(name = "bearerAuth")
public class LessonController {

    private final CourseService courseService;

    @DeleteMapping("/{lessonId}")
    @Operation(summary = "Delete a lesson (INSTRUCTOR only) — fails if any student has progress")
    public ResponseEntity<Void> deleteLesson(
            @PathVariable UUID lessonId,
            @AuthenticationPrincipal UserPrincipal principal) {
        courseService.deleteLesson(lessonId, principal.getId());
        return ResponseEntity.noContent().build();
    }
}
