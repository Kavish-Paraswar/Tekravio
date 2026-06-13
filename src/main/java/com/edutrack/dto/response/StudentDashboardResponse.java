package com.edutrack.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
public class StudentDashboardResponse {

    private List<ActiveEnrollmentItem> activeEnrollments;
    private List<CompletedCourseItem> completedCourses;
    private List<UpcomingQuizItem> upcomingQuizDeadlines;

    @Data
    @Builder
    public static class ActiveEnrollmentItem {
        private UUID enrollmentId;
        private UUID courseId;
        private String courseTitle;
        private String thumbnailUrl;
        private double progressPercentage;
        private LocalDateTime lastActivityAt;
        private LocalDateTime enrolledAt;
    }

    @Data
    @Builder
    public static class CompletedCourseItem {
        private UUID courseId;
        private String courseTitle;
        private String certificateCode;
        private String certificateUrl;
    }

    @Data
    @Builder
    public static class UpcomingQuizItem {
        private UUID quizId;
        private String quizTitle;
        private UUID courseId;
        private String courseTitle;
        private Integer attemptsRemaining;
    }
}
