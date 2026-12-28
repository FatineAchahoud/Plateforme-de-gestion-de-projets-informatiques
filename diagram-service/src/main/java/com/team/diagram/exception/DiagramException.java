package com.team.diagram.exception;

import org.springframework.http.HttpStatus;

public class DiagramException extends RuntimeException {

    private final HttpStatus status;

    public DiagramException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
