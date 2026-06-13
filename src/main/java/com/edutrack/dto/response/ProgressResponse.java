package com.edutrack.dto.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.UUID;

@Data
@Builder
public class ProgressResponse {

    private UUID enrollmentId;
    private UUID courseId;
    private String courseTitle;
    private int totalLessons;
    private long completedLessons;
    private double percentage;
    private List<UUID> incompleteLessonIds;
}
