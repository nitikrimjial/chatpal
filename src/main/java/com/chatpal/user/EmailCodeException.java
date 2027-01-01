package com.chatpal.user;

import org.springframework.http.HttpStatus;

/** Something to tell the person entering or requesting a code. The message is shown to them as it is. */
public class EmailCodeException extends RuntimeException {

    private final HttpStatus status;

    EmailCodeException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
