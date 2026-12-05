package com.team.project.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class InvalidInvitationException extends RuntimeException {

    private final HttpStatus status;

    public InvalidInvitationException(String message) {
        this(message, HttpStatus.BAD_REQUEST);
    }

    public InvalidInvitationException(String message, HttpStatus status) {
        super(message);
        this.status = status;
    }
}
