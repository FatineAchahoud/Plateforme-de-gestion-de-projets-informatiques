package com.team.desktop.github;

/* Une erreur renvoyée par integration-service (ou "service injoignable", status = 0) */
public class ApiException extends Exception {

    private final int status;

    public ApiException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }
}