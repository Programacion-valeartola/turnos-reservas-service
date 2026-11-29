package com.valeartola.turnos.domain.exception;

/** No se pudo publicar un mensaje hacia la cátedra (Kafka no disponible). */
public class MessagingUnavailableException extends RuntimeException {

    public static final String CODE = "MESSAGING_UNAVAILABLE";

    public MessagingUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}