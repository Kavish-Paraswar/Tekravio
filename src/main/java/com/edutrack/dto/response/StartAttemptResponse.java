package com.edutrack.dto.response;

import com.edutrack.domain.enums.AttemptStatus;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class StartAttemptResponse {

    private UUID attemptId;
    private UUID quizId;
    private String quizTitle;
    private Integer attemptNumber;
    private AttemptStatus status;          // Always IN_PROGRESS
    private Integer maxAttempts;
    private Integer attemptsRemaining;
    private Integer timeoutMinutes;
    private LocalDateTime startedAt;
    private String message;
}
