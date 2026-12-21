package org.sid.creditservice.services;

import org.springframework.http.HttpStatus;

// Erreur métier dont le message peut être montré au client (REST et MCP)
public class CreditException extends RuntimeException {
    private final HttpStatus status;

    public CreditException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
