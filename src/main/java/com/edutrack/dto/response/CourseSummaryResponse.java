package com.edutrack.dto.response;

import com.edutrack.domain.enums.Category;
import com.edutrack.domain.enums.Difficulty;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
public class CourseSummaryResponse {

    private UUID id;
    private String title;
    private String thumbnailUrl;
    private String instructorName;
    private BigDecimal price;
    private long enrollmentCount;
    private Double averageRating;
    private Difficulty difficulty;
    private Category category;
}
