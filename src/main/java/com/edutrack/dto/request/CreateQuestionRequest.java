package com.edutrack.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.util.List;

@Data
public class CreateQuestionRequest {

    @NotBlank(message = "Question text is required")
    private String text;

    @NotNull(message = "Question order is required")
    @Positive(message = "Question order must be positive")
    private Integer questionOrder;

    @NotNull(message = "Options are required")
    @NotEmpty(message = "At least two options are required")
    @Valid
    private List<CreateOptionRequest> options;
}
