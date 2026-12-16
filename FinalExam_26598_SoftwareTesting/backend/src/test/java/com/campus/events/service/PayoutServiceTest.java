package com.campus.events.service;

import com.campus.events.model.Event;
import com.campus.events.model.Ticket;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Unit tests for commission/net-payout maths and the payout release rule (REQ-30, REQ-31, BR-3, BR-4). TC-PY-01..03. */
class PayoutServiceTest {

    private Ticket ticket(String price, String fee, String status, boolean feeRefunded) {
        Ticket t = new Ticket();
        t.setPricePaid(new BigDecimal(price));
        t.setFeePaid(new BigDecimal(fee));
        t.setStatus(status);
        t.setFeeRefunded(feeRefunded);
        return t;
    }

    @Test
    void netPayoutIsGrossMinusRefunds_feeKeptOnAttendeeRefund() {
        Map<String, BigDecimal> c = PayoutService.calculate(List.of(
                ticket("100.00", "5.00", "VALID", false),
                ticket("100.00", "5.00", "CHECKED_IN", false),
                ticket("50.00", "2.50", "REFUNDED", false)));
        assertEquals(new BigDecimal("250.00"), c.get("gross"));
        assertEquals(new BigDecimal("50.00"), c.get("refunds"));
        assertEquals(new BigDecimal("200.00"), c.get("net"));
        assertEquals(new BigDecimal("12.50"), c.get("commission")); // fee on the refunded ticket is kept (BR-3)
    }

    @Test
    void feeIsNotCommissionWhenOrganizerCancelled() {
        Map<String, BigDecimal> c = PayoutService.calculate(List.of(ticket("100.00", "5.00", "REFUNDED", true)));
        assertEquals(new BigDecimal("0.00"), c.get("net"));
        assertEquals(new BigDecimal("0.00"), c.get("commission"));
    }

    @Test
    void payoutIsNotEligibleBeforeEventEnds() {
        Event e = new Event();
        e.setStartTime(Instant.now().plus(2, ChronoUnit.DAYS));
        e.setRefundWindowHours(48);
        assertTrue(PayoutService.eligibleAt(e).isAfter(Instant.now()));
    }

    @Test
    void payoutEligibleAfterEndAndRefundWindow() {
        Event e = new Event();
        e.setStartTime(Instant.now().minus(2, ChronoUnit.DAYS));
        e.setEndTime(Instant.now().minus(2, ChronoUnit.DAYS).plus(4, ChronoUnit.HOURS));
        e.setRefundWindowHours(48);
        assertTrue(PayoutService.eligibleAt(e).isBefore(Instant.now()));
    }
}
