package com.edutrack.dto.response;

import com.edutrack.domain.enums.LessonType;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class WatchProgressResponse {

    private UUID lessonId;
    private String lessonTitle;
    private LessonType lessonType;

    // VIDEO fields
    private Double watchPercentage;
    private Integer watchedMinutes;
    private boolean unlockedForCompletion;    // true when watchPercentage >= 80

    // ARTICLE fields
    private LocalDateTime articleOpenedAt;
    private Long minutesSinceOpened;          // null until opened
    private boolean readTimeElapsed;          // true when >= minimumReadMinutes

    private boolean completed;
    private LocalDateTime completedAt;

    private String message;
}
