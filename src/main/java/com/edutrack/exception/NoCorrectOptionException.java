package com.edutrack.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.UNPROCESSABLE_ENTITY)
public class NoCorrectOptionException extends RuntimeException {

    public NoCorrectOptionException(String message) {
        super(message);
    }
}
