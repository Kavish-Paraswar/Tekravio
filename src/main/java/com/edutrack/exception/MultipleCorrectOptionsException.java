package com.edutrack.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.UNPROCESSABLE_ENTITY)
public class MultipleCorrectOptionsException extends RuntimeException {

    public MultipleCorrectOptionsException(String message) {
        super(message);
    }
}
