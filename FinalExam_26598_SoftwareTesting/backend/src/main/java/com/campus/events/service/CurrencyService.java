package com.campus.events.service;

import com.campus.events.config.AppProperties;
import com.campus.events.security.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

/** Multi-currency support (SRS 1.4). Rates are relative to USD and come from configuration. */
@Service
@RequiredArgsConstructor
public class CurrencyService {
    private final AppProperties props;

    public Map<String, BigDecimal> rates() { return props.getRates(); }

    public BigDecimal convert(BigDecimal amount, String from, String to) {
        if (to == null || to.isBlank() || to.equalsIgnoreCase(from)) return amount;
        BigDecimal rf = rate(from), rt = rate(to);
        int scale = to.equalsIgnoreCase("RWF") || to.equalsIgnoreCase("XAF") ? 0 : 2;
        return amount.divide(rf, 10, RoundingMode.HALF_UP).multiply(rt).setScale(scale, RoundingMode.HALF_UP);
    }

    private BigDecimal rate(String c) {
        BigDecimal r = props.getRates().get(c.toUpperCase());
        if (r == null) throw ApiException.badRequest("Unsupported currency: " + c);
        return r;
    }
}
