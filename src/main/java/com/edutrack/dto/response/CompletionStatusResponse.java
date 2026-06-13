package com.edutrack.dto.response;

import lombok.Builder;
import lombok.Data;

import java.util.UUID;

@Data
@Builder
public class CompletionStatusResponse {

    private UUID enrollmentId;
    private UUID courseId;
    private boolean lessonsComplete;
    private boolean quizzesPassed;
    private boolean eligible;
    private String certificateCode;
}
