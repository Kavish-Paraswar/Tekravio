package com.edutrack.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.FORBIDDEN)
public class CourseNotCompletedException extends RuntimeException {

    public CourseNotCompletedException(String message) {
        super(message);
    }
}
