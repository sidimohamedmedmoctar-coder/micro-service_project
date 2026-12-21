package org.sid.analyticsservice.security;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

// Transmet le jeton de l'appelant aux appels OpenFeign : le service appelé applique les mêmes droits
@Component
public class TokenRelayInterceptor implements RequestInterceptor {
    @Override
    public void apply(RequestTemplate template) {
        if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken user) {
            template.header("Authorization", "Bearer " + user.getToken().getTokenValue());
        }
    }
}
