package com.edutrack.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;
import java.util.UUID;

@Data
public class QuizAttemptRequest {

    @NotNull(message = "Answers are required")
    private List<AnswerRequest> answers;

    @Data
    public static class AnswerRequest {
        @NotNull(message = "Question ID is required")
        private UUID questionId;

        @NotNull(message = "Selected option ID is required")
        private UUID selectedOptionId;
    }
}
