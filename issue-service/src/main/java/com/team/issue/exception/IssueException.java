package com.team.issue.exception;

import org.springframework.http.HttpStatus;

/* Une erreur métier avec son code HTTP : 400, 401, 403, 404 ou 502 */
public class IssueException extends RuntimeException {

    private final HttpStatus status;

    public IssueException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
