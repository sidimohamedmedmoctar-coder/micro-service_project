package org.sid.creditservice.entities;

import jakarta.persistence.*;

import java.time.Instant;

// Code à usage unique, créé depuis une session Angular authentifiée puis envoyé au bot Telegram
@Entity
public class TelegramLinkCode {
    @Id
    private String code;
    @Embedded
    private CustomerIdentity owner;
    private Instant expiresAt;

    protected TelegramLinkCode() {
    }

    public TelegramLinkCode(String code, CustomerIdentity owner, Instant expiresAt) {
        this.code = code;
        this.owner = owner;
        this.expiresAt = expiresAt;
    }

    public String getCode() { return code; }
    public CustomerIdentity getOwner() { return owner; }
    public Instant getExpiresAt() { return expiresAt; }
}
