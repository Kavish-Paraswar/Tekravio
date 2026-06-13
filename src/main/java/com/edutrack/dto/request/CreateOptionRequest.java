package com.edutrack.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CreateOptionRequest {

    @NotBlank(message = "Option text is required")
    private String text;

    @NotNull(message = "Correct flag is required")
    private Boolean correct;
}
