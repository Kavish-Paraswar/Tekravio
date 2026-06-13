package com.edutrack.domain.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "lesson_progress",
    uniqueConstraints = @UniqueConstraint(columnNames = {"enrollment_id", "lesson_id"}))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class LessonProgress {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "enrollment_id", nullable = false)
    private Enrollment enrollment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lesson_id", nullable = false)
    private Lesson lesson;

    @Column(nullable = false)
    @Builder.Default
    private boolean completed = false;

    @Column
    private LocalDateTime completedAt;

    // ─── VIDEO lesson consumption tracking ───────────────────────────────────
    /**
     * Percentage of the video watched (0–100).
     * VIDEO lesson cannot be marked complete until watchPercentage >= 80.
     */
    @Column(precision = 5, scale = 2)
    @Builder.Default
    private Double watchPercentage = 0.0;

    /**
     * Accumulated watched minutes (for VIDEO lessons).
     */
    @Column
    @Builder.Default
    private Integer watchedMinutes = 0;

    // ─── ARTICLE lesson consumption tracking ─────────────────────────────────
    /**
     * Timestamp when student first opened the article.
     * ARTICLE lesson cannot be marked complete until it has been opened
     * and a minimum read time has elapsed.
     */
    @Column
    private LocalDateTime articleOpenedAt;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
