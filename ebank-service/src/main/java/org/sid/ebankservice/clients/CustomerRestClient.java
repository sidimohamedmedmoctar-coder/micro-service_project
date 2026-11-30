package org.sid.ebankservice.clients;

import org.sid.ebankservice.model.Customer;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

// Client OpenFeign : customer-service est retrouvé dans Eureka par son nom.
// Chaque appel passe par un circuit breaker Resilience4J ; en cas d'échec, le fallback répond à sa place.
@FeignClient(name = "customer-service", fallback = CustomerRestClientFallback.class)
public interface CustomerRestClient {

    @GetMapping("/customers/{id}")
    Customer findCustomerById(@PathVariable("id") Long id);
}
