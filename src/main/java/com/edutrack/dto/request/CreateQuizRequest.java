package com.edutrack.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.util.List;

@Data
public class CreateQuizRequest {

    @NotBlank(message = "Quiz title is required")
    private String title;

    @Min(value = 1, message = "Pass percentage must be at least 1")
    @Max(value = 100, message = "Pass percentage cannot exceed 100")
    private Integer passPercentage = 70;

    @Min(value = 1, message = "Max attempts must be at least 1")
    private Integer maxAttempts = 3;

    @Positive(message = "Timeout must be positive")
    private Integer timeoutMinutes;

    @NotNull(message = "At least one question is required")
    @NotEmpty(message = "At least one question is required")
    @Valid
    private List<CreateQuestionRequest> questions;
}
