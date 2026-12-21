package org.sid.creditservice.security;

import org.sid.creditservice.entities.CustomerIdentity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

// Identité du client connecté, lue dans le jeton signé par Keycloak
public final class CurrentCustomer {
    private CurrentCustomer() {
    }

    public static CustomerIdentity of(JwtAuthenticationToken user) {
        Jwt jwt = user.getToken();
        Number customerId = jwt.getClaim("customerId");
        return new CustomerIdentity(jwt.getSubject(), jwt.getClaimAsString("preferred_username"),
                jwt.getClaimAsString("name"), customerId == null ? null : customerId.longValue());
    }
}
