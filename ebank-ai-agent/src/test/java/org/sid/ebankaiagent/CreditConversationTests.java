package org.sid.ebankaiagent;

import org.junit.jupiter.api.Test;
import org.sid.ebankaiagent.mcp.CreditMcpClient;
import org.sid.ebankaiagent.mcp.CreditToolException;
import org.sid.ebankaiagent.telegram.CreditConversation;
import org.sid.ebankaiagent.telegram.CreditConversation.Reply;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

// Un dépôt Telegram n'atteint credit-service qu'après la confirmation explicite du client
class CreditConversationTests {
    private final CreditMcpClient client = mock(CreditMcpClient.class);
    private final CreditConversation conversation = new CreditConversation(client);

    private void acceptSubmit() {
        when(client.submit(any(), any(), anyInt(), any())).thenReturn(new CreditMcpClient.CreditRequest(
                "CR-1", new BigDecimal("50000"), 24, "TELEGRAM", "PENDING", "En attente", Instant.now(), null));
    }

    private void neverSubmitted() {
        verify(client, never()).submit(any(), any(), anyInt(), any());
    }

    @Test
    void guidedDepositIsSubmittedOnceAfterConfirmation() {
        acceptSubmit();
        conversation.start("c", List.of());
        assertTrue(conversation.answer("c", "50 000 DH").text().contains("durée"));
        Reply summary = conversation.answer("c", "24 mois");
        assertNotNull(summary.draftId());
        neverSubmitted();
        assertTrue(conversation.confirm("c", summary.draftId()).text().contains("CR-1"));
        // Second clic sur le même bouton : rien de plus n'est envoyé
        assertTrue(conversation.confirm("c", summary.draftId()).text().contains("plus valable"));
        verify(client, times(1)).submit(eq("c"), eq(new BigDecimal("50000")), eq(24), eq(summary.draftId()));
    }

    @Test
    void interruptedOrCancelledDepositCreatesNothing() {
        conversation.start("c", List.of());
        conversation.answer("c", "50000");
        assertNull(conversation.pendingDraftId("c"));
        Reply summary = conversation.start("c", List.of("50000", "24"));
        // Un message quelconque ne vaut pas confirmation
        assertNull(conversation.answer("c", "quel est mon solde ?"));
        assertTrue(conversation.cancel("c", summary.draftId()).text().contains("annulée"));
        neverSubmitted();
    }

    @Test
    void anotherChatOrAnOldButtonCannotConfirm() {
        Reply old = conversation.start("c", List.of("50000", "24"));
        assertTrue(conversation.confirm("autre", old.draftId()).text().contains("plus valable"));
        conversation.start("c", List.of("60000", "36"));
        assertTrue(conversation.confirm("c", old.draftId()).text().contains("plus valable"));
        neverSubmitted();
    }

    @Test
    void invalidAmountIsRefusedAndFailureKeepsTheDraft() {
        doThrow(new CreditToolException("Montant refusé")).when(client).check(eq(new BigDecimal("10")), anyInt());
        assertTrue(conversation.start("c", List.of("10", "24")).text().startsWith("Montant refusé"));
        assertNull(conversation.pendingDraftId("c"));

        Reply summary = conversation.start("c", List.of("50000", "24"));
        when(client.submit(any(), any(), anyInt(), any())).thenThrow(new IllegalStateException("service arrêté"));
        assertThrows(IllegalStateException.class, () -> conversation.confirm("c", summary.draftId()));
        assertEquals(summary.draftId(), conversation.pendingDraftId("c"));
    }
}
