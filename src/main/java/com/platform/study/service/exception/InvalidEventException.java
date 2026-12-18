package com.platform.study.service.exception;

/** A Kafka payload that cannot be used. Retrying cannot fix it, so it goes straight to the dead-letter topic. */
public class InvalidEventException extends RuntimeException {

    public InvalidEventException(String message) {
        super(message);
    }

    public InvalidEventException(String message, Throwable cause) {
        super(message, cause);
    }
}