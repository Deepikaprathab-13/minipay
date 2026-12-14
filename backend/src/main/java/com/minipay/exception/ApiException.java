package com.minipay.exception;

import org.springframework.http.HttpStatus;

/** Business-rule error that carries the HTTP status we want to return. */
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
