package com.edutrack.dto.request;

import com.edutrack.domain.enums.LessonType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

@Data
public class CreateLessonRequest {

    @NotBlank(message = "Lesson title is required")
    private String title;

    private String contentUrl;

    @Positive(message = "Duration must be positive")
    private Integer durationMinutes;

    @NotNull(message = "Lesson order is required")
    @Positive(message = "Lesson order must be positive")
    private Integer lessonOrder;

    @NotNull(message = "Lesson type is required")
    private LessonType type;
}
