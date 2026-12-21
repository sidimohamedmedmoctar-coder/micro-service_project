package org.sid.creditservice.web;

import org.sid.creditservice.entities.TelegramLinkCode;
import org.sid.creditservice.security.CurrentCustomer;
import org.sid.creditservice.services.TelegramLinkService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;

// Association du compte Telegram, depuis une session Angular authentifiée
@RestController
@RequestMapping("/telegram-links")
@PreAuthorize("hasRole('CLIENT')")
public class TelegramLinkController {
    private final TelegramLinkService linkService;

    public TelegramLinkController(TelegramLinkService linkService) {
        this.linkService = linkService;
    }

    public record LinkCode(String code, Instant expiresAt) {
    }

    public record LinkStatus(boolean linked, Instant linkedAt) {
    }

    @PostMapping("/code")
    public LinkCode createCode(JwtAuthenticationToken user) {
        TelegramLinkCode code = linkService.createCode(CurrentCustomer.of(user));
        return new LinkCode(code.getCode(), code.getExpiresAt());
    }

    @GetMapping("/me")
    public LinkStatus status(JwtAuthenticationToken user) {
        return linkService.findByOwner(user.getToken().getSubject())
                .map(link -> new LinkStatus(true, link.getLinkedAt()))
                .orElse(new LinkStatus(false, null));
    }

    @DeleteMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlink(JwtAuthenticationToken user) {
        linkService.unlink(user.getToken().getSubject());
    }
}
