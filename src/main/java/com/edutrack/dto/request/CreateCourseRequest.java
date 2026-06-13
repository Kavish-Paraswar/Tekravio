package com.edutrack.dto.request;

import com.edutrack.domain.enums.Category;
import com.edutrack.domain.enums.Difficulty;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class CreateCourseRequest {

    @NotBlank(message = "Title is required")
    @Size(min = 5, max = 100, message = "Course title must be between 5 and 100 characters")
    private String title;

    private String description;

    private String thumbnailUrl;

    @NotNull(message = "Category is required")
    private Category category;

    @NotNull(message = "Difficulty is required")
    private Difficulty difficulty;

    @NotNull(message = "Price is required")
    @DecimalMin(value = "0.00", message = "Price cannot be negative")
    @DecimalMax(value = "99999.99", message = "Price cannot exceed 99999.99")
    private BigDecimal price;
}
