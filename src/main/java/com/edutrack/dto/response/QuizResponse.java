package com.edutrack.dto.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.UUID;

@Data
@Builder
public class QuizResponse {

    private UUID id;
    private String title;
    private Integer passPercentage;
    private Integer maxAttempts;
    private Integer timeoutMinutes;
    private List<QuestionResponse> questions;

    @Data
    @Builder
    public static class QuestionResponse {
        private UUID id;
        private String text;
        private Integer questionOrder;
        private List<OptionResponse> options;
    }

    @Data
    @Builder
    public static class OptionResponse {
        private UUID id;
        private String text;
        // NOTE: 'correct' field is intentionally omitted for student-facing responses
    }
}
