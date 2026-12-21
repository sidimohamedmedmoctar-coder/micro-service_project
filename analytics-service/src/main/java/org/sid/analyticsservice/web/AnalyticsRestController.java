package org.sid.analyticsservice.web;

import org.sid.analyticsservice.clients.CreditRestClient;
import org.sid.analyticsservice.clients.CreditStats;
import org.sid.analyticsservice.services.AnalyticsService;
import org.sid.analyticsservice.services.OperationsSnapshot;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.time.LocalDate;

// Tableau de bord : réservé au conseiller
@RestController
@RequestMapping("/analytics")
@PreAuthorize("hasRole('CONSEILLER')")
public class AnalyticsRestController {
    private final AnalyticsService analyticsService;
    private final CreditRestClient creditRestClient;

    public AnalyticsRestController(AnalyticsService analyticsService, CreditRestClient creditRestClient) {
        this.analyticsService = analyticsService;
        this.creditRestClient = creditRestClient;
    }

    @GetMapping("/operations")
    public OperationsSnapshot operations(@RequestParam(defaultValue = "15") int minutes) {
        return analyticsService.snapshot(limit(minutes));
    }

    // Server-Sent Events : un instantané toutes les 2 secondes. Le flux s'arrête au bout de 4 minutes
    // et Angular se reconnecte avec un jeton renouvelé.
    @GetMapping(path = "/operations/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<OperationsSnapshot> stream(@RequestParam(defaultValue = "15") int minutes) {
        int period = limit(minutes);
        return Flux.interval(Duration.ZERO, Duration.ofSeconds(2))
                .onBackpressureDrop()
                .take(Duration.ofMinutes(4))
                .map(tick -> analyticsService.snapshot(period));
    }

    @GetMapping("/credits")
    public CreditStats credits(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return creditRestClient.stats(from == null ? null : from.toString(), to == null ? null : to.toString());
    }

    private int limit(int minutes) {
        return Math.max(1, Math.min(minutes, 24 * 60));
    }
}
