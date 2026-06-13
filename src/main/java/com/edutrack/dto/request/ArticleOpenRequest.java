package com.edutrack.dto.request;

import lombok.Data;

/**
 * Request body for opening an article lesson.
 * No fields required — the act of calling the endpoint records the openedAt timestamp.
 * Minimum read time is enforced server-side (2 minutes default).
 */
@Data
public class ArticleOpenRequest {
    // Intentionally empty — server records the timestamp of the HTTP call
}
