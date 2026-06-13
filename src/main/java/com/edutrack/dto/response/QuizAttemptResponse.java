package com.edutrack.dto.response;

import com.edutrack.domain.enums.AttemptStatus;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class QuizAttemptResponse {

    private UUID id;
    private UUID quizId;
    private String quizTitle;
    private Integer attemptNumber;
    private Double score;
    private AttemptStatus status;
    private LocalDateTime submittedAt;
    private boolean passed;
    private double passPercentage;
}
