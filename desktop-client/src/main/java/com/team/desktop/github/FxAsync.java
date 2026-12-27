package com.team.desktop.github;

import java.util.function.Consumer;

import javafx.application.Platform;

/* Lance un appel HTTP en arrière-plan, puis revient sur le fil de l'interface avec le résultat */
public final class FxAsync {

    @FunctionalInterface
    public interface ApiCall<T> {
        T call() throws ApiException;
    }

    private FxAsync() {
    }

    public static <T> void run(ApiCall<T> call, Consumer<T> onSuccess, Consumer<ApiException> onError) {
        Thread worker = new Thread(() -> {
            try {
                T result = call.call();
                Platform.runLater(() -> onSuccess.accept(result));
            } catch (ApiException e) {
                Platform.runLater(() -> onError.accept(e));
            }
        });
        worker.setDaemon(true);   /* ne bloque pas la fermeture de l'application */
        worker.start();
    }
}