package com.edutrack.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
public class ModuleResponse {

    private UUID id;
    private String title;
    private String description;
    private Integer moduleOrder;
    private List<LessonResponse> lessons;
    private LocalDateTime createdAt;
}
