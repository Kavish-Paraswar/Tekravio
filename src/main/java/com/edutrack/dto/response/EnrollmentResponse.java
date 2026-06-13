package com.edutrack.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class EnrollmentResponse {

    private UUID id;
    private UUID courseId;
    private String courseTitle;
    private UUID studentId;
    private String studentName;
    private LocalDateTime enrolledAt;
    private String certificateCode;
    private String certificateUrl;
}
