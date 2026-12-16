package com.campus.events.service;

import com.campus.events.model.PromoCode;
import com.campus.events.model.TicketType;
import com.campus.events.security.ApiException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Unit tests for REQ-13 (promo, group pricing) and the platform fee rule (BR-3). Test cases TC-TK-03..05, TC-PY-03. */
class PricingServiceTest {

    private TicketType type(String id, String price) {
        TicketType t = new TicketType();
        t.setId(id);
        t.setEventId("e1");
        t.setPrice(new BigDecimal(price));
        return t;
    }

    private PromoCode percent(String pct) {
        PromoCode p = new PromoCode();
        p.setCode("P");
        p.setPercentOff(new BigDecimal(pct));
        return p;
    }

    @Test
    void tenPercentPromoOnHundredGivesNinety() {
        var q = PricingService.quote(List.of(new PricingService.Item(type("a", "50.00"), 2)), percent("10"), BigDecimal.ZERO);
        assertEquals(new BigDecimal("100.00"), q.subtotal());
        assertEquals(new BigDecimal("10.00"), q.discount());
        assertEquals(new BigDecimal("90.00"), q.total());
    }

    @Test
    void platformFeeIsPercentageOfNetAmount() {
        var q = PricingService.quote(List.of(new PricingService.Item(type("a", "100.00"), 1)), null, new BigDecimal("0.05"));
        assertEquals(new BigDecimal("5.00"), q.platformFee());
        assertEquals(new BigDecimal("105.00"), q.total());
    }

    @Test
    void groupPriceAppliesOnlyAtThreshold() {
        TicketType t = type("a", "25.00");
        t.setGroupMinQty(4);
        t.setGroupPrice(new BigDecimal("20.00"));
        assertEquals(new BigDecimal("25.00"), PricingService.unitPrice(t, 3));
        assertEquals(new BigDecimal("20.00"), PricingService.unitPrice(t, 4));
    }

    @Test
    void fixedAmountPromoNeverExceedsSubtotal() {
        PromoCode p = new PromoCode();
        p.setCode("BIG");
        p.setAmountOff(new BigDecimal("500"));
        var q = PricingService.quote(List.of(new PricingService.Item(type("a", "30.00"), 1)), p, BigDecimal.ZERO);
        assertEquals(new BigDecimal("30.00"), q.discount());
        assertEquals(new BigDecimal("0.00"), q.total());
    }

    @Test
    void lineDiscountsSumToTotalDiscount() {
        var q = PricingService.quote(List.of(
                new PricingService.Item(type("a", "10.00"), 1),
                new PricingService.Item(type("b", "10.00"), 1),
                new PricingService.Item(type("c", "10.00"), 1)), percent("10"), BigDecimal.ZERO);
        BigDecimal sum = q.lines().stream().map(PricingService.PricedLine::discount).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(q.discount(), sum);
    }

    @Test
    void expiredPromoIsRejectedWithClearMessage() {
        PromoCode p = percent("10");
        p.setValidTo(Instant.now().minus(1, ChronoUnit.DAYS));
        ApiException e = assertThrows(ApiException.class, () -> PricingService.validatePromo(p, Instant.now()));
        assertTrue(e.getMessage().toLowerCase().contains("expired"));
    }

    @Test
    void exhaustedPromoIsRejected() {
        PromoCode p = percent("10");
        p.setMaxUses(5);
        p.setUses(5);
        assertThrows(ApiException.class, () -> PricingService.validatePromo(p, Instant.now()));
    }

    @Test
    void promoRestrictedToAnotherEventGivesNoDiscount() {
        PromoCode p = percent("50");
        p.setEventId("other");
        var q = PricingService.quote(List.of(new PricingService.Item(type("a", "40.00"), 1)), p, BigDecimal.ZERO);
        assertEquals(new BigDecimal("0.00"), q.discount());
    }
}
