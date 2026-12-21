package org.sid.creditservice.web;

import org.sid.creditservice.entities.Channel;
import org.sid.creditservice.entities.CreditRequest;
import org.sid.creditservice.entities.CreditStatus;
import org.sid.creditservice.security.CurrentCustomer;
import org.sid.creditservice.services.CreditException;
import org.sid.creditservice.services.CreditService;
import org.sid.creditservice.services.CreditStats;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/credit-requests")
public class CreditRequestController {
    private final CreditService creditService;

    public CreditRequestController(CreditService creditService) {
        this.creditService = creditService;
    }

    public record NewCreditRequest(BigDecimal amount, Integer durationMonths) {
    }

    public record Decision(CreditStatus decision, String reason) {
    }

    // Dépôt depuis Angular : le propriétaire vient toujours du jeton, jamais du corps de la requête
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CLIENT')")
    public CreditRequestDto submit(@RequestBody NewCreditRequest body, JwtAuthenticationToken user) {
        return CreditRequestDto.from(creditService.submit(CurrentCustomer.of(user), body.amount(),
                body.durationMonths(), Channel.ANGULAR, null));
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('CLIENT')")
    public List<CreditRequestDto> mine(JwtAuthenticationToken user) {
        return creditService.findByOwner(user.getToken().getSubject()).stream().map(CreditRequestDto::from).toList();
    }

    // Le conseiller voit toutes les demandes, un client uniquement les siennes
    @GetMapping("/{reference}")
    @PreAuthorize("hasAnyRole('CLIENT','CONSEILLER')")
    public CreditRequestDto one(@PathVariable String reference, JwtAuthenticationToken user) {
        CreditRequest request = creditService.findByReference(reference);
        boolean advisor = user.getAuthorities().stream().anyMatch(a -> "ROLE_CONSEILLER".equals(a.getAuthority()));
        if (!advisor && !request.getOwner().userId().equals(user.getToken().getSubject())) {
            throw new CreditException(HttpStatus.FORBIDDEN, "Cette demande appartient à un autre client");
        }
        return CreditRequestDto.from(request);
    }

    @GetMapping
    @PreAuthorize("hasRole('CONSEILLER')")
    public List<CreditRequestDto> search(@RequestParam(required = false) LocalDate from,
                                         @RequestParam(required = false) LocalDate to,
                                         @RequestParam(required = false) CreditStatus status) {
        return creditService.search(from, to, status).stream().map(CreditRequestDto::from).toList();
    }

    @PutMapping("/{reference}/decision")
    @PreAuthorize("hasRole('CONSEILLER')")
    public CreditRequestDto decide(@PathVariable String reference, @RequestBody Decision body, JwtAuthenticationToken user) {
        return CreditRequestDto.from(creditService.decide(reference, body.decision(), body.reason(), user.getName()));
    }

    // Indicateurs du tableau de bord, filtrés sur la période de dépôt
    @GetMapping("/stats")
    @PreAuthorize("hasRole('CONSEILLER')")
    public CreditStats stats(@RequestParam(required = false) LocalDate from,
                             @RequestParam(required = false) LocalDate to) {
        return creditService.stats(from, to);
    }
}
