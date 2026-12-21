package org.sid.creditservice.services;

import org.sid.creditservice.config.CreditProperties;
import org.sid.creditservice.entities.CustomerIdentity;
import org.sid.creditservice.entities.TelegramLink;
import org.sid.creditservice.entities.TelegramLinkCode;
import org.sid.creditservice.repositories.TelegramLinkCodeRepository;
import org.sid.creditservice.repositories.TelegramLinkRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;
import java.util.Optional;

// Association d'un compte Telegram à une identité vérifiée par Keycloak
@Service
@Transactional
public class TelegramLinkService {
    private final TelegramLinkRepository links;
    private final TelegramLinkCodeRepository codes;
    private final CreditProperties properties;

    public TelegramLinkService(TelegramLinkRepository links, TelegramLinkCodeRepository codes, CreditProperties properties) {
        this.links = links;
        this.codes = codes;
        this.properties = properties;
    }

    // Appelé depuis Angular : l'identité vient du jeton, un nouveau code annule le précédent
    public TelegramLinkCode createCode(CustomerIdentity owner) {
        codes.deleteByOwnerUserId(owner.userId());
        return codes.save(new TelegramLinkCode(CreditService.randomCode(8), owner,
                Instant.now().plus(properties.telegramCodeValidity())));
    }

    // Appelé par le bot (MCP) : le code prouve que la personne a une session Angular authentifiée
    public TelegramLink link(String code, String chatId) {
        String normalized = code == null ? "" : code.strip().toUpperCase(Locale.ROOT);
        TelegramLinkCode linkCode = codes.findById(normalized)
                .filter(c -> c.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new CreditException(HttpStatus.BAD_REQUEST,
                        "Code invalide ou expiré. Générez un nouveau code dans votre espace Angular"));
        codes.delete(linkCode);
        links.deleteByOwnerUserId(linkCode.getOwner().userId());
        links.flush();
        return links.save(new TelegramLink(chatId, linkCode.getOwner()));
    }

    public void unlink(String userId) {
        links.deleteByOwnerUserId(userId);
    }

    @Transactional(readOnly = true)
    public Optional<TelegramLink> findByOwner(String userId) {
        return links.findByOwnerUserId(userId);
    }

    @Transactional(readOnly = true)
    public Optional<TelegramLink> findByChat(String chatId) {
        return links.findById(chatId);
    }

    @Transactional(readOnly = true)
    public CustomerIdentity requireOwner(String chatId) {
        return findByChat(chatId).map(TelegramLink::getOwner)
                .orElseThrow(() -> new CreditException(HttpStatus.FORBIDDEN,
                        "Ce compte Telegram n'est associé à aucun client E-Bank"));
    }
}
