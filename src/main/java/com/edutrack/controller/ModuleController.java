package com.edutrack.controller;

import com.edutrack.dto.request.CreateLessonRequest;
import com.edutrack.dto.request.CreateQuizRequest;
import com.edutrack.dto.response.LessonResponse;
import com.edutrack.dto.response.QuizResponse;
import com.edutrack.security.UserPrincipal;
import com.edutrack.service.CourseService;
import com.edutrack.service.QuizService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/modules")
@RequiredArgsConstructor
@Tag(name = "Modules", description = "Module and lesson management (INSTRUCTOR only)")
@SecurityRequirement(name = "bearerAuth")
public class ModuleController {

    private final CourseService courseService;
    private final QuizService quizService;

    @PostMapping("/{moduleId}/lessons")
    @Operation(summary = "Add a lesson to a module (INSTRUCTOR only)")
    public ResponseEntity<LessonResponse> addLesson(
            @PathVariable UUID moduleId,
            @Valid @RequestBody CreateLessonRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(courseService.addLesson(moduleId, request, principal.getId()));
    }

    @PostMapping("/{moduleId}/quizzes")
    @Operation(summary = "Add a quiz to a module (INSTRUCTOR only)")
    public ResponseEntity<QuizResponse> addQuiz(
            @PathVariable UUID moduleId,
            @Valid @RequestBody CreateQuizRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(quizService.createQuiz(moduleId, request, principal.getId()));
    }
}
