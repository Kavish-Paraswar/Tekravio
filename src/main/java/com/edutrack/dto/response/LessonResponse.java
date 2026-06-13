package com.edutrack.dto.response;

import com.edutrack.domain.enums.LessonType;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class LessonResponse {

    private UUID id;
    private String title;
    private String contentUrl;
    private Integer durationMinutes;
    private Integer lessonOrder;
    private LessonType type;
    private LocalDateTime createdAt;
}
