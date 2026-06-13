package com.edutrack.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.FORBIDDEN)
public class MaxAttemptsExceededException extends RuntimeException {

    public MaxAttemptsExceededException(String message) {
        super(message);
    }
}
