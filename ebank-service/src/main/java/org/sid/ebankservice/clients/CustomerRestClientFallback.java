package org.sid.ebankservice.clients;

import org.sid.ebankservice.model.Customer;
import org.springframework.stereotype.Component;

// Réponse de secours utilisée par le circuit breaker quand customer-service ne répond pas
// (service arrêté, erreur ou délai dépassé) : ebank-service continue de fonctionner.
@Component
public class CustomerRestClientFallback implements CustomerRestClient {

    @Override
    public Customer findCustomerById(Long id) {
        return Customer.builder()
                .id(id)
                .name("Non disponible")
                .email("Non disponible")
                .build();
    }
}
