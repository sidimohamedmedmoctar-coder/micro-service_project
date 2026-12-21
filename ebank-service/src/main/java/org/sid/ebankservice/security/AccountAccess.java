package org.sid.ebankservice.security;

import org.sid.ebankservice.repositories.BankAccountRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

// Un client n'accède qu'à ses propres comptes (utilisé par @PreAuthorize)
@Component("accountAccess")
public class AccountAccess {
    private final BankAccountRepository repository;

    public AccountAccess(BankAccountRepository repository) {
        this.repository = repository;
    }

    public static Long customerId(Jwt jwt) {
        Number id = jwt.getClaim("customerId");
        return id == null ? null : id.longValue();
    }

    public boolean isOwner(Authentication authentication, String accountId) {
        if (!(authentication.getPrincipal() instanceof Jwt jwt)) {
            return false;
        }
        Long customerId = customerId(jwt);
        return customerId != null && repository.findById(accountId)
                .map(account -> account.getCustomerId() == customerId).orElse(false);
    }
}
