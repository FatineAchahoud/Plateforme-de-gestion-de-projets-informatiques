package com.team.desktop;

/* Qui utilise l'application. TEMPORAIRE : un id saisi à la main, remplacé plus tard par le JWT du login */
public class Session {

    private volatile String userId;   /* volatile : lu depuis les fils d'arrière-plan */

    public Session(String userId) {
        this.userId = userId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }
}