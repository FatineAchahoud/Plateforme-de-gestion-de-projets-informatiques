package com.team.dashboard.exception;

import org.springframework.http.HttpStatus;

/* Une erreur renvoyée au client avec son code HTTP (401, 403, 404, 502) */
public class DashboardException extends RuntimeException {

    private final HttpStatus status;

    public DashboardException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
