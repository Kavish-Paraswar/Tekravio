package com.edutrack.controller;

import com.edutrack.dto.request.QuizAttemptRequest;
import com.edutrack.dto.response.QuizAttemptResponse;
import com.edutrack.dto.response.QuizResponse;
import com.edutrack.dto.response.StartAttemptResponse;
import com.edutrack.security.UserPrincipal;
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

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/quizzes")
@RequiredArgsConstructor
@Tag(name = "Quizzes", description = "Quiz attempt lifecycle: start → IN_PROGRESS → submit → PASSED/FAILED")
@SecurityRequirement(name = "bearerAuth")
public class QuizController {

    private final QuizService quizService;

    @GetMapping("/{quizId}")
    @Operation(summary = "Get quiz — correct answers are stripped from student-facing response")
    public ResponseEntity<QuizResponse> getQuiz(@PathVariable UUID quizId) {
        return ResponseEntity.ok(quizService.getQuiz(quizId));
    }

    /**
     * Step 1: Start a quiz attempt. Returns an attemptId required for submission.
     * Enforces: enrolled, not already passed, not at maxAttempts, no current IN_PROGRESS attempt.
     */
    @PostMapping("/{quizId}/attempts/start")
    @Operation(summary = "Start a quiz attempt (STUDENT only) — creates an IN_PROGRESS attempt, returns attemptId")
    public ResponseEntity<StartAttemptResponse> startAttempt(
            @PathVariable UUID quizId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(quizService.startAttempt(quizId, principal.getId()));
    }

    /**
     * Step 2: Submit answers for the IN_PROGRESS attempt.
     * Scores the submission and transitions status to PASSED or FAILED.
     */
    @PostMapping("/{quizId}/attempts/{attemptId}/submit")
    @Operation(summary = "Submit quiz answers (STUDENT only) — scores attempt and transitions IN_PROGRESS → PASSED/FAILED")
    public ResponseEntity<QuizAttemptResponse> submitAttempt(
            @PathVariable UUID quizId,
            @PathVariable UUID attemptId,
            @Valid @RequestBody QuizAttemptRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(
                quizService.submitAttempt(quizId, attemptId, request, principal.getId()));
    }

    /**
     * Returns submitted attempt history (newest first).
     * IN_PROGRESS attempts are excluded — only PASSED/FAILED shown.
     */
    @GetMapping("/{quizId}/my-attempts")
    @Operation(summary = "Get attempt history (STUDENT only) — newest first, IN_PROGRESS excluded")
    public ResponseEntity<List<QuizAttemptResponse>> getMyAttempts(
            @PathVariable UUID quizId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(quizService.getMyAttempts(quizId, principal.getId()));
    }
}
