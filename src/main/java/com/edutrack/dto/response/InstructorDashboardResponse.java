package com.edutrack.dto.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.UUID;

@Data
@Builder
public class InstructorDashboardResponse {

    private int totalPublishedCourses;
    private long totalStudentsEnrolled;
    private List<CourseStatItem> courseStats;

    @Data
    @Builder
    public static class CourseStatItem {
        private UUID courseId;
        private String courseTitle;
        private long enrollmentCount;
        private Double averageQuizScore;
        private double completionRate;
    }
}
