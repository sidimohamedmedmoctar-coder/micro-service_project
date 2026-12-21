package org.sid.creditservice;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sid.creditservice.mcp.CreditMcpTools;
import org.sid.creditservice.repositories.CreditRequestRepository;
import org.sid.creditservice.services.CreditException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Scénario de démonstration du professeur : deux canaux, une décision, et les accès interdits
@SpringBootTest
@AutoConfigureMockMvc
class CreditScenarioTests {
    @Autowired MockMvc mvc;
    @Autowired CreditMcpTools mcp;
    @Autowired CreditRequestRepository repository;
    private final JsonMapper json = JsonMapper.builder().build();

    private static final JwtRequestPostProcessor CLIENT1 = user("u1", "client1", "CLIENT");
    private static final JwtRequestPostProcessor CLIENT2 = user("u2", "client2", "CLIENT");
    private static final JwtRequestPostProcessor ADVISOR = user("a1", "conseiller1", "CONSEILLER");

    private static JwtRequestPostProcessor user(String sub, String name, String role) {
        return jwt().jwt(j -> j.subject(sub).claim("preferred_username", name).claim("name", name).claim("customerId", 1L))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @BeforeEach
    void clean() {
        repository.deleteAll();
    }

    private String depositFromAngular() throws Exception {
        String body = mvc.perform(post("/credit-requests").with(CLIENT1).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":50000,\"durationMonths\":24}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.statusLabel").value("En attente"))
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("reference").asString();
    }

    private void linkTelegram(String chatId) throws Exception {
        JsonNode code = json.readTree(mvc.perform(post("/telegram-links/code").with(CLIENT1))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertTrue(mcp.linkTelegramAccount(code.get("code").asString(), chatId).linked());
        // Le code est à usage unique
        assertThrows(CreditException.class, () -> mcp.linkTelegramAccount(code.get("code").asString(), "autre"));
    }

    private void decide(String reference, String decision, int expected) throws Exception {
        mvc.perform(put("/credit-requests/" + reference + "/decision").with(ADVISOR)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"" + decision + "\",\"reason\":\"Dossier étudié\"}"))
                .andExpect(status().is(expected));
    }

    @Test
    void bothChannelsFeedTheSameCustomerAndDashboard() throws Exception {
        depositFromAngular();
        linkTelegram("chat-1");
        String telegramRef = mcp.submitCreditRequest("chat-1", new BigDecimal("80000"), 36, "conf-1").reference();
        // Un double envoi de la même confirmation ne crée pas de seconde demande
        assertEquals(telegramRef, mcp.submitCreditRequest("chat-1", new BigDecimal("80000"), 36, "conf-1").reference());

        mvc.perform(get("/credit-requests/mine").with(CLIENT1)).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/credit-requests").with(ADVISOR)).andExpect(jsonPath("$.length()").value(2));

        decide(telegramRef, "ACCEPTED", 200);
        decide(telegramRef, "REJECTED", 409);
        mvc.perform(get("/credit-requests/" + telegramRef).with(CLIENT1))
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.decisionReason").value("Dossier étudié"));
        mvc.perform(get("/credit-requests/stats").with(ADVISOR))
                .andExpect(jsonPath("$.pending").value(1)).andExpect(jsonPath("$.accepted").value(1))
                .andExpect(jsonPath("$.averageDecisionSeconds").isNumber())
                .andExpect(jsonPath("$.byChannel.TELEGRAM").value(1));
        mvc.perform(get("/credit-requests/stats").param("to", "2020-01-01").with(ADVISOR))
                .andExpect(jsonPath("$.total").value(0));
        assertEquals("Acceptée", mcp.getMyCreditRequests("chat-1").getFirst().statusLabel());
    }

    @Test
    void forbiddenAccesses() throws Exception {
        String reference = depositFromAngular();
        mvc.perform(get("/credit-requests/" + reference)).andExpect(status().isUnauthorized());
        mvc.perform(get("/credit-requests/" + reference).with(CLIENT2)).andExpect(status().isForbidden());
        mvc.perform(get("/credit-requests/stats").with(CLIENT1)).andExpect(status().isForbidden());
        mvc.perform(get("/credit-requests").with(CLIENT1)).andExpect(status().isForbidden());
        mvc.perform(put("/credit-requests/" + reference + "/decision").with(CLIENT1)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"ACCEPTED\",\"reason\":\"x\"}"))
                .andExpect(status().isForbidden());
        // Le serveur MCP est réservé au chatbot
        mvc.perform(post("/mcp").with(CLIENT1).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        assertThrows(CreditException.class, () -> mcp.getMyCreditRequests("discussion-inconnue"));
    }

    @Test
    void invalidRequestsAreRejected() throws Exception {
        for (String body : new String[]{"{\"amount\":10,\"durationMonths\":24}", "{\"amount\":50000,\"durationMonths\":1}", "{}"}) {
            mvc.perform(post("/credit-requests").with(CLIENT1).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        String reference = depositFromAngular();
        mvc.perform(put("/credit-requests/" + reference + "/decision").with(ADVISOR)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"REJECTED\",\"reason\":\" \"}"))
                .andExpect(status().isBadRequest());
        assertEquals(1, repository.count());
    }
}
