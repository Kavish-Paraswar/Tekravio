package com.edutrack.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class QuizAlreadyPassedException extends RuntimeException {

    public QuizAlreadyPassedException(String message) {
        super(message);
    }
}
