package com.edutrack.dto.response;

import com.edutrack.domain.enums.Category;
import com.edutrack.domain.enums.Difficulty;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
public class CourseResponse {

    private UUID id;
    private String title;
    private String description;
    private String thumbnailUrl;
    private Category category;
    private Difficulty difficulty;
    private BigDecimal price;
    private boolean published;
    private String instructorName;
    private UUID instructorId;
    private long enrollmentCount;
    private Double averageRating;
    private int totalModules;
    private LocalDateTime createdAt;
    private List<ModuleResponse> modules;
}
