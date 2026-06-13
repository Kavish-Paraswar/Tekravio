package com.edutrack.domain.enums;

public enum AttemptStatus {
    /**
     * Attempt has been started but answers not yet submitted.
     * Only ONE in-progress attempt is allowed at a time.
     */
    IN_PROGRESS,

    /**
     * Attempt was submitted and score >= passPercentage.
     */
    PASSED,

    /**
     * Attempt was submitted and score < passPercentage.
     */
    FAILED
}
