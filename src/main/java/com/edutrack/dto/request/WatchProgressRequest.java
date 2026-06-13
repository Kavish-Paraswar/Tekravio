package com.edutrack.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class WatchProgressRequest {

    /**
     * Current watch percentage of the video (0–100).
     * Must be >= 80 to unlock lesson completion.
     */
    @NotNull(message = "watchPercentage is required")
    @DecimalMin(value = "0.0", message = "watchPercentage cannot be negative")
    @DecimalMax(value = "100.0", message = "watchPercentage cannot exceed 100")
    private Double watchPercentage;

    /**
     * Total minutes actually watched (cumulative, not session-based).
     */
    @NotNull(message = "watchedMinutes is required")
    @Min(value = 0, message = "watchedMinutes cannot be negative")
    private Integer watchedMinutes;
}
