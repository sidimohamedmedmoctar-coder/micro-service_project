package org.sid.creditservice.entities;

import jakarta.persistence.*;

import java.time.Instant;

// Association entre une discussion Telegram et une identité E-Bank
@Entity
public class TelegramLink {
    @Id
    private String chatId;
    @Embedded
    private CustomerIdentity owner;
    private Instant linkedAt;

    protected TelegramLink() {
    }

    public TelegramLink(String chatId, CustomerIdentity owner) {
        this.chatId = chatId;
        this.owner = owner;
        this.linkedAt = Instant.now();
    }

    public String getChatId() { return chatId; }
    public CustomerIdentity getOwner() { return owner; }
    public Instant getLinkedAt() { return linkedAt; }
}
