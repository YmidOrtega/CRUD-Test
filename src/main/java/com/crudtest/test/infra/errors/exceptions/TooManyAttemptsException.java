package com.crudtest.test.infra.errors.exceptions;

import lombok.Getter;

@Getter
public class TooManyAttemptsException extends RuntimeException {
    private final long retryAfterSeconds;

    public TooManyAttemptsException(long retryAfterSeconds) {
        super("Demasiados intentos. Prueba de nuevo más tarde");
        this.retryAfterSeconds = retryAfterSeconds;
    }
}
