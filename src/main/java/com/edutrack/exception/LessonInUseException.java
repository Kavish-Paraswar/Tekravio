package com.edutrack.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class LessonInUseException extends RuntimeException {

    public LessonInUseException(String message) {
        super(message);
    }
}
