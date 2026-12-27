package com.team.dashboard.exception;

/*
 * task-service ou issue-service n'a pas répondu correctement.
 * Ce n'est PAS une erreur pour le client : le tableau de bord continue avec ce qu'il a
 * et met tasksAvailable / issuesAvailable à false.
 */
public class ServiceUnavailableException extends RuntimeException {

    public ServiceUnavailableException(String message) {
        super(message);
    }
}
