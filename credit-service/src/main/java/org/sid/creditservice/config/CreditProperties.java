package org.sid.creditservice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.math.BigDecimal;
import java.time.Duration;

// Règles de validation, fournies par config-service (config-repo/credit-service.properties)
@ConfigurationProperties(prefix = "credit")
public record CreditProperties(
        @DefaultValue("1000") BigDecimal minAmount,
        @DefaultValue("1000000") BigDecimal maxAmount,
        @DefaultValue("6") int minDurationMonths,
        @DefaultValue("360") int maxDurationMonths,
        @DefaultValue("10m") Duration telegramCodeValidity) {
}
