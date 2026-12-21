package org.sid.creditservice.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

// Identité vérifiée par Keycloak. userId est le claim "sub" du jeton : il identifie le propriétaire.
@Embeddable
public record CustomerIdentity(
        @Column(name = "owner_id", nullable = false) String userId,
        String username,
        String fullName,
        Long customerId) {
}
