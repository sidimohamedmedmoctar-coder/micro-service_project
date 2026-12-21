package org.sid.ebankaiagent.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.Map;

// Jeton du compte de service du chatbot (OAuth 2.0 client credentials), renouvelé peu avant son expiration
@Service
public class ChatbotTokenService {
    private final RestClient restClient = RestClient.create();
    private final String tokenUri;
    private final String clientId;
    private final String clientSecret;
    private String token;
    private Instant renewAt = Instant.EPOCH;

    public ChatbotTokenService(@Value("${chatbot.oauth2.token-uri}") String tokenUri,
                               @Value("${chatbot.oauth2.client-id}") String clientId,
                               @Value("${chatbot.oauth2.client-secret}") String clientSecret) {
        this.tokenUri = tokenUri;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    public synchronized String getToken() {
        if (Instant.now().isAfter(renewAt)) {
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("grant_type", "client_credentials");
            form.add("client_id", clientId);
            form.add("client_secret", clientSecret);
            Map<?, ?> response = restClient.post().uri(tokenUri)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                    .retrieve().body(Map.class);
            token = (String) response.get("access_token");
            renewAt = Instant.now().plusSeconds(((Number) response.get("expires_in")).longValue() - 30);
        }
        return token;
    }
}
