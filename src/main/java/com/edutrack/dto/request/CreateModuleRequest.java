package com.edutrack.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

@Data
public class CreateModuleRequest {

    @NotBlank(message = "Module title is required")
    private String title;

    private String description;

    @NotNull(message = "Module order is required")
    @Positive(message = "Module order must be positive")
    private Integer moduleOrder;
}
