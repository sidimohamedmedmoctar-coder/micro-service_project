package org.sid.creditservice.services;

import org.sid.creditservice.config.CreditProperties;
import org.sid.creditservice.entities.Channel;
import org.sid.creditservice.entities.CreditRequest;
import org.sid.creditservice.entities.CreditStatus;
import org.sid.creditservice.entities.CustomerIdentity;
import org.sid.creditservice.repositories.CreditRequestRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Year;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

// Règles métier communes aux deux canaux de dépôt (Angular et Telegram)
@Service
@Transactional
public class CreditService {
    // Alphabet sans caractères ambigus (0/O, 1/I)
    static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final CreditRequestRepository repository;
    private final CreditProperties rules;

    public CreditService(CreditRequestRepository repository, CreditProperties rules) {
        this.repository = repository;
        this.rules = rules;
    }

    public void validate(BigDecimal amount, Integer durationMonths) {
        if (amount == null || amount.compareTo(rules.minAmount()) < 0 || amount.compareTo(rules.maxAmount()) > 0) {
            throw new CreditException(HttpStatus.BAD_REQUEST, "Le montant doit être compris entre %s et %s DH"
                    .formatted(rules.minAmount().toPlainString(), rules.maxAmount().toPlainString()));
        }
        if (amount.stripTrailingZeros().scale() > 2) {
            throw new CreditException(HttpStatus.BAD_REQUEST, "Le montant accepte au plus deux décimales");
        }
        if (durationMonths == null || durationMonths < rules.minDurationMonths() || durationMonths > rules.maxDurationMonths()) {
            throw new CreditException(HttpStatus.BAD_REQUEST, "La durée doit être comprise entre %d et %d mois"
                    .formatted(rules.minDurationMonths(), rules.maxDurationMonths()));
        }
    }

    // confirmationId (Telegram) rend le dépôt idempotent : la même confirmation renvoie la même demande
    public CreditRequest submit(CustomerIdentity owner, BigDecimal amount, Integer durationMonths,
                                Channel channel, String confirmationId) {
        validate(amount, durationMonths);
        if (confirmationId != null) {
            Optional<CreditRequest> existing = repository.findByConfirmationId(confirmationId);
            if (existing.isPresent()) {
                if (!existing.get().getOwner().userId().equals(owner.userId())) {
                    throw new CreditException(HttpStatus.CONFLICT, "Cette confirmation a déjà été utilisée");
                }
                return existing.get();
            }
        }
        String reference = "CR-" + Year.now() + "-" + randomCode(6);
        return repository.saveAndFlush(
                new CreditRequest(reference, owner, amount, durationMonths, channel, confirmationId));
    }

    @Transactional(readOnly = true)
    public List<CreditRequest> findByOwner(String userId) {
        return repository.findByOwnerUserIdOrderByCreatedAtDesc(userId);
    }

    @Transactional(readOnly = true)
    public CreditRequest findByReference(String reference) {
        return repository.findByReference(reference)
                .orElseThrow(() -> new CreditException(HttpStatus.NOT_FOUND, "Demande introuvable : " + reference));
    }

    @Transactional(readOnly = true)
    public List<CreditRequest> search(LocalDate from, LocalDate to, CreditStatus status) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new CreditException(HttpStatus.BAD_REQUEST, "La date de début doit précéder la date de fin");
        }
        ZoneId zone = ZoneId.systemDefault();
        Instant start = (from == null ? LocalDate.of(2000, 1, 1) : from).atStartOfDay(zone).toInstant();
        Instant end = (to == null ? LocalDate.of(2999, 1, 1) : to).plusDays(1).atStartOfDay(zone).toInstant();
        return repository.search(start, end, status);
    }

    // Une demande traitée conserve sa décision : une seconde décision est refusée (409)
    public CreditRequest decide(String reference, CreditStatus decision, String reason, String advisor) {
        if (decision == null || decision == CreditStatus.PENDING) {
            throw new CreditException(HttpStatus.BAD_REQUEST, "La décision doit être ACCEPTED ou REJECTED");
        }
        if (reason == null || reason.isBlank() || reason.length() > 500) {
            throw new CreditException(HttpStatus.BAD_REQUEST, "Le motif est obligatoire (500 caractères au plus)");
        }
        CreditRequest request = findByReference(reference);
        if (request.getStatus() != CreditStatus.PENDING) {
            throw new CreditException(HttpStatus.CONFLICT, "Cette demande a déjà été traitée : sa décision est conservée");
        }
        request.decide(decision, reason.strip(), advisor);
        return repository.saveAndFlush(request);
    }

    @Transactional(readOnly = true)
    public CreditStats stats(LocalDate from, LocalDate to) {
        List<CreditRequest> requests = search(from, to, null);
        OptionalDouble average = requests.stream()
                .filter(r -> r.getDecidedAt() != null)
                .mapToDouble(r -> Duration.between(r.getCreatedAt(), r.getDecidedAt()).toMillis() / 1000.0)
                .average();
        Map<Channel, Long> byChannel = new EnumMap<>(Channel.class);
        for (Channel channel : Channel.values()) {
            byChannel.put(channel, requests.stream().filter(r -> r.getChannel() == channel).count());
        }
        return new CreditStats(requests.size(), count(requests, CreditStatus.PENDING),
                count(requests, CreditStatus.ACCEPTED), count(requests, CreditStatus.REJECTED),
                average.isPresent() ? average.getAsDouble() : null, byChannel);
    }

    private long count(List<CreditRequest> requests, CreditStatus status) {
        return requests.stream().filter(r -> r.getStatus() == status).count();
    }

    static String randomCode(int length) {
        StringBuilder code = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            code.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }
}
