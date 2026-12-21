package org.sid.ebankaiagent.telegram;

import org.sid.ebankaiagent.mcp.CreditMcpClient;
import org.sid.ebankaiagent.mcp.CreditToolException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

// Dépôt d'une demande de crédit sur Telegram : montant, durée, récapitulatif, puis confirmation explicite.
// Le brouillon reste en mémoire : credit-service n'est appelé qu'à la confirmation, un échange interrompu
// ne crée donc aucune demande.
@Component
public class CreditConversation {
    static final Duration VALIDITY = Duration.ofMinutes(10);
    private static final Set<String> YES = Set.of("CONFIRMER", "CONFIRME", "OUI");
    private static final Set<String> NO = Set.of("ANNULER", "NON", "/ANNULER");
    private static final String EXPIRED = "Cette proposition n'est plus valable. "
            + "Envoyez /mesdemandes pour voir vos demandes, ou /credit pour en déposer une.";

    private final CreditMcpClient creditClient;
    private final Map<String, Draft> drafts = new ConcurrentHashMap<>();

    public CreditConversation(CreditMcpClient creditClient) {
        this.creditClient = creditClient;
    }

    // Brouillon : une valeur null reste à demander. id sert d'identifiant de confirmation (dépôt idempotent)
    private record Draft(String id, BigDecimal amount, Integer durationMonths, Instant expiresAt) {
    }

    // Message à envoyer ; draftId est présent quand il faut ajouter les boutons Confirmer et Annuler
    public record Reply(String text, String draftId) {
        static Reply of(String text) {
            return new Reply(text, null);
        }
    }

    // /credit : guide le client question par question ; /credit 50000 24 : va directement au récapitulatif
    public Reply start(String chatId, List<String> arguments) {
        drafts.remove(chatId);
        if (arguments.isEmpty()) {
            save(chatId, null, null);
            return Reply.of("Nouvelle demande de crédit. Quel montant souhaitez-vous, en dirhams ?");
        }
        BigDecimal amount = number(arguments.getFirst());
        BigDecimal duration = arguments.size() == 2 ? number(arguments.get(1)) : null;
        if (amount == null || duration == null) {
            return Reply.of("Format attendu : /credit montant durée, par exemple /credit 50000 24");
        }
        return finish(chatId, amount, duration);
    }

    // Réponse à une question en cours. Retourne null si le message ne concerne pas le dépôt
    public Reply answer(String chatId, String text) {
        Draft draft = current(chatId);
        if (draft == null) {
            return null;
        }
        String word = text.strip().toUpperCase(Locale.ROOT);
        if (NO.contains(word)) {
            return cancel(chatId, draft.id());
        }
        if (draft.amount() == null) {
            BigDecimal amount = number(text);
            if (amount == null) {
                return Reply.of("Indiquez le montant en chiffres, par exemple 50000 (ou ANNULER).");
            }
            save(chatId, amount, null);
            return Reply.of("Sur quelle durée, en mois ?");
        }
        if (draft.durationMonths() == null) {
            BigDecimal duration = number(text);
            if (duration == null) {
                return Reply.of("Indiquez la durée en mois, par exemple 24 (ou ANNULER).");
            }
            return finish(chatId, draft.amount(), duration);
        }
        return YES.contains(word) ? confirm(chatId, draft.id()) : null;
    }

    // Vérifie la demande auprès de credit-service et prépare le récapitulatif. N'enregistre rien
    public void prepare(String chatId, BigDecimal amount, int durationMonths) {
        creditClient.check(amount, durationMonths);
        save(chatId, amount, durationMonths);
    }

    // Identifiant du brouillon prêt à être confirmé, ou null
    public String pendingDraftId(String chatId) {
        Draft draft = current(chatId);
        return draft == null || draft.durationMonths() == null ? null : draft.id();
    }

    public Reply summary(String chatId) {
        Draft draft = current(chatId);
        return new Reply("""
                Récapitulatif de votre demande de crédit :
                Montant : %s DH
                Durée : %d mois

                Confirmez-vous le dépôt ? Rien n'est enregistré avant votre confirmation.
                (boutons ci-dessous, ou répondez CONFIRMER / ANNULER)"""
                .formatted(format(draft.amount()), draft.durationMonths()), draft.id());
    }

    public Reply confirm(String chatId, String draftId) {
        Draft draft = current(chatId);
        if (draft == null || draft.durationMonths() == null || !draft.id().equals(draftId)) {
            return Reply.of(EXPIRED);
        }
        // En cas de panne, le brouillon est gardé : une nouvelle confirmation ne crée pas de doublon
        CreditMcpClient.CreditRequest request =
                creditClient.submit(chatId, draft.amount(), draft.durationMonths(), draft.id());
        drafts.remove(chatId, draft);
        return Reply.of("""
                Votre demande est enregistrée.
                Référence : %s
                Statut : %s

                Envoyez /mesdemandes pour suivre son traitement.""".formatted(request.reference(), request.statusLabel()));
    }

    public Reply cancel(String chatId, String draftId) {
        Draft draft = current(chatId);
        if (draft == null || !draft.id().equals(draftId)) {
            return Reply.of(EXPIRED);
        }
        drafts.remove(chatId, draft);
        return Reply.of("Demande annulée. Rien n'a été enregistré.");
    }

    // Extension « Suivi des demandes via Telegram »
    public Reply myRequests(String chatId) {
        List<CreditMcpClient.CreditRequest> requests = creditClient.myRequests(chatId);
        if (requests.isEmpty()) {
            return Reply.of("Vous n'avez aucune demande de crédit. Envoyez /credit pour en déposer une.");
        }
        StringBuilder text = new StringBuilder("Vos demandes de crédit :");
        for (CreditMcpClient.CreditRequest r : requests) {
            text.append("\n\n%s : %s\n%s DH sur %d mois, déposée via %s".formatted(r.reference(), r.statusLabel(),
                    format(r.amount()), r.durationMonths(), "TELEGRAM".equals(r.channel()) ? "Telegram" : "l'application web"));
            if (r.decisionReason() != null) {
                text.append("\nMotif : ").append(r.decisionReason());
            }
        }
        return Reply.of(text.toString());
    }

    private Reply finish(String chatId, BigDecimal amount, BigDecimal duration) {
        int months;
        try {
            months = duration.intValueExact();
        } catch (ArithmeticException e) {
            return Reply.of("La durée doit être un nombre entier de mois, par exemple 24.");
        }
        try {
            prepare(chatId, amount, months);
        } catch (CreditToolException e) {
            drafts.remove(chatId);
            return Reply.of(e.getMessage() + ". Envoyez /credit pour recommencer.");
        }
        return summary(chatId);
    }

    private void save(String chatId, BigDecimal amount, Integer durationMonths) {
        drafts.put(chatId, new Draft(UUID.randomUUID().toString(), amount, durationMonths, Instant.now().plus(VALIDITY)));
    }

    private Draft current(String chatId) {
        Draft draft = drafts.get(chatId);
        if (draft != null && draft.expiresAt().isBefore(Instant.now())) {
            drafts.remove(chatId, draft);
            return null;
        }
        return draft;
    }

    // Accepte « 50000 », « 50 000 », « 50000,50 », « 50000 DH » et « 24 mois »
    private static BigDecimal number(String text) {
        String digits = text.toLowerCase(Locale.ROOT).replaceAll("(dirhams?|dhs?|mad|mois)\\s*$", "")
                .replaceAll("[\\s\\u00a0\\u202f]", "").replace(',', '.');
        return digits.matches("\\d{1,12}(\\.\\d{1,2})?") ? new BigDecimal(digits) : null;
    }

    private static String format(BigDecimal amount) {
        return NumberFormat.getNumberInstance(Locale.FRANCE).format(amount).replaceAll("[\\u00a0\\u202f]", " ");
    }
}
