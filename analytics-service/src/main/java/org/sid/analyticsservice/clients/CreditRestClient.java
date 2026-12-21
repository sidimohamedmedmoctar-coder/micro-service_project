package org.sid.analyticsservice.clients;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

// Les indicateurs de crédit viennent de credit-service, avec le jeton du conseiller connecté
@FeignClient(name = "credit-service")
public interface CreditRestClient {
    @GetMapping("/credit-requests/stats")
    CreditStats stats(@RequestParam(name = "from", required = false) String from,
                      @RequestParam(name = "to", required = false) String to);
}
