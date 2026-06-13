package com.edutrack.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class QuizAttemptInProgressException extends RuntimeException {

    public QuizAttemptInProgressException(String message) {
        super(message);
    }
}
