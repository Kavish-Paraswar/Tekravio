package com.edutrack.domain.entity;

import com.edutrack.domain.enums.AttemptStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "quiz_attempts")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class QuizAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "quiz_id", nullable = false)
    private Quiz quiz;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false)
    private User student;

    @Column(nullable = false)
    private Integer attemptNumber;

    /**
     * Score is null while status = IN_PROGRESS (not yet submitted).
     * Populated after submission.
     */
    @Column
    private Double score;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private AttemptStatus status = AttemptStatus.IN_PROGRESS;

    /**
     * Selected option IDs per question. Populated on submission.
     */
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "attempt_answers",
        joinColumns = @JoinColumn(name = "attempt_id"))
    @Column(name = "selected_option_id")
    @Builder.Default
    private List<UUID> selectedOptionIds = new ArrayList<>();

    /**
     * When the student started the attempt (status = IN_PROGRESS).
     */
    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime startedAt;

    /**
     * When the student submitted answers (status transitions to PASSED/FAILED).
     * Null while still IN_PROGRESS.
     */
    @Column
    private LocalDateTime submittedAt;
}
