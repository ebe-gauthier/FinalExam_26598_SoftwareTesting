package com.campus.events.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

@Data
@Component
@ConfigurationProperties(prefix = "app")
public class AppProperties {
    private String corsOrigins = "http://localhost:5173";
    private String jwtSecret = "change-me-jwt-secret-at-least-32-characters-long";
    private int jwtTtlMinutes = 120;
    private String qrSecret = "change-me-qr-signing-secret-at-least-32-chars";
    private int holdMinutes = 10;
    private BigDecimal commissionRate = new BigDecimal("0.05");
    private boolean devMode = true;
    private boolean seed = true;
    private boolean notificationsFail = false;
    private int rateLimitPerMinute = 60;
    private int loginRateLimitPerMinute = 10;
    private Map<String, BigDecimal> rates = new HashMap<>();
}
