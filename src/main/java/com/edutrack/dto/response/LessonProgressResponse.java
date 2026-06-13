package com.edutrack.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class LessonProgressResponse {

    private UUID lessonId;
    private String lessonTitle;
    private boolean completed;
    private LocalDateTime completedAt;
}
