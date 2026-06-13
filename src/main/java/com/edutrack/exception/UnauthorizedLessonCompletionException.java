package com.edutrack.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.FORBIDDEN)
public class UnauthorizedLessonCompletionException extends RuntimeException {

    public UnauthorizedLessonCompletionException(String message) {
        super(message);
    }
}
